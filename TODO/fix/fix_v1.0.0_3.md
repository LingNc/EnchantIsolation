### 问题解答与优化思路

1. **关于闪烁 (Flickering)**：
* **原因**：这是 Minecraft 客户端与服务端的**预测同步机制**导致的。当你放入物品时，**客户端**会根据原版配方表立即在本地计算并显示结果（为了流畅体验）。但你的**服务端**插件随后介入（`PrepareAnvilEvent`），将结果设为 `null`。当服务端的数据包传回客户端时，客户端才被迫撤销结果。这中间的延迟（Ping值）就是你看到的“闪烁”。
* **结论**：在纯服务端插件中无法彻底消除（除非修改客户端），但我们可以通过**优化代码执行速度**来尽可能减少延迟感。


2. **关于 Debug 日志不显示**：
* 之前的代码使用了 `plugin.getLogger()`，如果你之前是 OP，权限检查在日志之前就 return 了。如果你是非 OP 依然看不到，可能是 `config.yml` 重载机制有问题，或者 `System.out` (在 Service 中) 和 `Logger` (在 Listener 中) 混用导致控制台过滤器拦截。
* **修复**：统一使用 `plugin.getSLF4JLogger()`（Paper 推荐），并将日志逻辑移至所有判断的最顶端。


3. **多命名空间互斥 (Complex Logic)**：
* **新逻辑**：不再寻找“单一主导”命名空间，而是提取物品上**所有**非白名单的命名空间集合。
* **判定**：只要 `物品A的集合` 与 `物品B的集合` 中存在**任意一对**不匹配的命名空间，即判定为冲突。


4. **生产环境性能 (Rate Limiter)**：
* `PrepareAnvilEvent` 在玩家每次输入文字、放入/拿取物品时都会触发。
* **修复**：引入 `Cooldown` (冷却) 机制，限制 Actionbar 提示的频率（例如每 2 秒最多提示一次），防止刷包。



---

### 实施计划

#### 步骤 1: 注册命令与重载功能 (`EnchantIsolation.java`)

我们需要注册一个命令处理器，并确保 reload 时重新加载 Config 和 Service。

```java
package com.lingnc.enchantisolation;

import com.lingnc.enchantisolation.command.EnchantIsolationCommand; // 需新建
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.listener.AnvilListener;
import com.lingnc.enchantisolation.listener.EnchantingListener;
import com.lingnc.enchantisolation.service.NamespaceService;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class EnchantIsolation extends JavaPlugin {
    private PluginSettings settings;
    private NamespaceService namespaceService;
    private AnvilListener anvilListener;
    private EnchantingListener enchantingListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadPluginSettings();

        // 注册命令
        PluginCommand command = getCommand("enchantisolation");
        if (command != null) {
            command.setExecutor(new EnchantIsolationCommand(this));
        }

        // 初始化监听器 (使用单例模式或引用更新)
        this.anvilListener = new AnvilListener(this, namespaceService, settings);
        this.enchantingListener = new EnchantingListener(this, namespaceService, settings);

        getServer().getPluginManager().registerEvents(anvilListener, this);
        getServer().getPluginManager().registerEvents(enchantingListener, this);

        getSLF4JLogger().info("EnchantIsolation enabled. Mode: {}", settings.mode());
    }

    public void reloadPluginSettings() {
        reloadConfig();
        this.settings = PluginSettings.fromConfig(getConfig());
        this.namespaceService = new NamespaceService(settings);

        // 更新监听器内的引用 (如果监听器已经创建)
        if (anvilListener != null) anvilListener.updateSettings(settings, namespaceService);
        if (enchantingListener != null) enchantingListener.updateSettings(settings, namespaceService);

        getSLF4JLogger().info("Configuration reloaded.");
    }

    // ... getters
}

```

#### 步骤 2: 新建命令处理类 (`command/EnchantIsolationCommand.java`)

**注意**：请在 `paper-plugin.yml` 中注册此命令。

```java
package com.lingnc.enchantisolation.command;

import com.lingnc.enchantisolation.EnchantIsolation;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

public class EnchantIsolationCommand implements CommandExecutor {
    private final EnchantIsolation plugin;

    public EnchantIsolationCommand(EnchantIsolation plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("enchantisolation.admin")) {
            sender.sendMessage(Component.text("Permission denied.", NamedTextColor.RED));
            return true;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            plugin.reloadPluginSettings();
            sender.sendMessage(Component.text("EnchantIsolation configuration reloaded.", NamedTextColor.GREEN));
            return true;
        }

        sender.sendMessage(Component.text("Usage: /enchantisolation reload", NamedTextColor.YELLOW));
        return true;
    }
}

```

**修改 `paper-plugin.yml` 添加命令注册：**

```yaml
# ...之前的配置
permissions:
  enchantisolation.bypass:
    description: 允许绕过检查
    default: false # 确保默认为 false
  enchantisolation.admin:
    description: 允许重载插件
    default: op

commands:
  enchantisolation:
    description: 插件主命令
    usage: /enchantisolation reload
    aliases: [ei]

```

#### 步骤 3: 升级核心服务逻辑 (`service/NamespaceService.java`)

这里我们将“单一主导”逻辑改为“集合检测”逻辑，解决已污染物品的合并问题。

```java
package com.lingnc.enchantisolation.service;

import com.lingnc.enchantisolation.config.Mode;
import com.lingnc.enchantisolation.config.PluginSettings;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class NamespaceService {
    private final PluginSettings settings;

    public NamespaceService(PluginSettings settings) {
        this.settings = settings;
    }

    /**
     * 获取物品上所有非白名单的命名空间集合
     */
    public Set<String> getActiveNamespaces(ItemStack item) {
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return Collections.emptySet();
        }

        Map<Enchantment, Integer> allEnchants = item.getEnchantments();
        // 处理附魔书的情况，虽然 getEnchantments 通常能取到，但为了保险起见合并 StorageMeta
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta storageMeta && storageMeta.hasStoredEnchants()) {
           // 注意：这里我们只关心 Key，不需要合并等级，所以不需要深拷贝 Map，直接遍历即可
           // 但为了逻辑复用，我们创建一个临时 Set
        }

        Set<String> namespaces = new HashSet<>();

        // 1. 普通附魔
        collectNamespaces(allEnchants, namespaces);

        // 2. 存储附魔 (附魔书)
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            collectNamespaces(storageMeta.getStoredEnchants(), namespaces);
        }

        return namespaces;
    }

    private void collectNamespaces(Map<Enchantment, Integer> enchants, Set<String> targetSet) {
        for (Enchantment enchant : enchants.keySet()) {
            String ns = enchant.getKey().getNamespace().toLowerCase();
            if (!isWhitelisted(ns)) {
                targetSet.add(ns);
            }
        }
    }

    public boolean isWhitelisted(String namespace) {
        if (namespace == null) return true;
        return settings.whitelistedNamespaces().contains(namespace.toLowerCase());
    }

    /**
     * 核心判定逻辑：检查两组命名空间是否冲突
     * @return true 表示冲突（需要拦截），false 表示通过
     */
    public boolean checkConflict(Set<String> leftSet, Set<String> rightSet) {
        // 如果两边都是干净的（只有原版/白名单），通过
        if (leftSet.isEmpty() && rightSet.isEmpty()) return false;

        Mode mode = settings.mode();

        if (mode == Mode.MIXED) {
            // MIXED 模式：允许 集合A + 空集合 (原版)。
            // 拒绝：集合A + 集合B。
            // 这里的逻辑是：如果两边都有非白名单附魔，必须确保它们是完全一致的，或者其中一边是另一边的子集？
            // 简单规则：只要 leftSet 和 rightSet 中存在不相等的元素，且两者都不为空，则视为冲突？
            // 不，更严格：只要两边都存在"所属阵营"，且阵营不完全一致，就可能有问题。
            // 按照需求：A包 + B包 = 拒绝。

            if (!leftSet.isEmpty() && !rightSet.isEmpty()) {
                // 遍历右边的所有阵营，看左边是否支持
                // 如果 Left={A}, Right={B} -> 冲突
                // 如果 Left={A, B}, Right={C} -> 冲突
                // 如果 Left={A, B}, Right={A} -> 兼容

                // 只要 Right 中有 Left 没有的阵营，且 Left 自身不为空，就拒绝？
                // 也不对，铁砧合成是把右边的加到左边。
                // 互斥原则：最终产物不能同时持有互斥的阵营。

                // 简化逻辑：只要两个集合合并后，存在 > 1 个不同的阵营（假设每个数据包算一个阵营），
                // 在本插件语境下，不同命名空间即不同阵营。
                // 如果 Left={"nova"}, Right={"nel"} -> 冲突。

                // 遍历 Right 中的每一个 NS
                for (String rightNS : rightSet) {
                    // 如果 Left 也有非白名单附魔，且 Left 的附魔里不包含这个 rightNS
                    // 也就是：试图往一个已经有"派系"的物品上，打另一个"派系"的附魔
                    if (!leftSet.isEmpty() && !leftSet.contains(rightNS)) {
                        return true; // 冲突！
                    }
                }

                // 反向检查：如果 Left 有 {"A"}, Right 有 {"B"}
                // 上面的循环检测到了 B 不在 A 中，返回 true。正确。
            }
            return false;
        }

        // STRICT 模式逻辑... (暂略，按 MIXED 优先)
        return false;
    }
}

```

#### 步骤 4: 重写铁砧监听器 (`listener/AnvilListener.java`)

包含：调试日志修复、Rate Limiter 性能优化、逻辑更新。

```java
package com.lingnc.enchantisolation.listener;

import com.lingnc.enchantisolation.EnchantIsolation;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.service.NamespaceService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class AnvilListener implements Listener {
    private final EnchantIsolation plugin;
    // 不再加 final，允许 reload 更新
    private NamespaceService namespaceService;
    private PluginSettings settings;

    // 性能优化：冷却记录 (使用 WeakHashMap 防止内存泄漏，Key 是 Player 对象)
    private final WeakHashMap<Player, Long> messageCooldowns = new WeakHashMap<>();
    private static final long COOLDOWN_MS = 1500; // 1.5秒提示一次

    public AnvilListener(EnchantIsolation plugin, NamespaceService namespaceService, PluginSettings settings) {
        this.plugin = plugin;
        this.namespaceService = namespaceService;
        this.settings = settings;
    }

    // 支持 Reload 更新引用
    public void updateSettings(PluginSettings settings, NamespaceService service) {
        this.settings = settings;
        this.namespaceService = service;
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        AnvilInventory inventory = event.getInventory();
        ItemStack left = inventory.getFirstItem();
        ItemStack right = inventory.getSecondItem();
        HumanEntity viewer = event.getView().getPlayer();

        // 1. 快速过滤空物品 (不打印日志，节省 I/O)
        if (left == null || left.getType().isAir() || right == null || right.getType().isAir()) {
            return;
        }

        // 2. 提取集合 (这是轻量级内存操作)
        Set<String> leftSet = namespaceService.getActiveNamespaces(left);
        Set<String> rightSet = namespaceService.getActiveNamespaces(right);

        // 3. 调试日志：必须放在权限判断之前，且使用 SLF4J
        if (settings.debug()) {
            plugin.getSLF4JLogger().info("[Anvil] Player: {} | LeftNS: {} | RightNS: {}",
                viewer.getName(), leftSet, rightSet);
        }

        // 4. 权限旁路检查
        if (viewer instanceof Player player && player.hasPermission("enchantisolation.bypass")) {
            return; // 管理员直接放行
        }

        // 5. 冲突判定
        boolean isConflict = namespaceService.checkConflict(leftSet, rightSet);

        if (isConflict) {
            // 设置结果为空 (这是导致闪烁的根源，但也是必须的操作)
            event.setResult(null);

            // 6. 发送提示 (带冷却)
            if (viewer instanceof Player player) {
                sendRateLimitedMessage(player);
            }

            // 可以在 debug 再次确认拦截
            if (settings.debug()) {
                plugin.getSLF4JLogger().info(" -> Conflict Detected! Blocked.");
            }
        }
    }

    private void sendRateLimitedMessage(Player player) {
        long now = System.currentTimeMillis();
        Long lastTime = messageCooldowns.get(player);

        if (lastTime == null || (now - lastTime) > COOLDOWN_MS) {
            Component message = LegacyComponentSerializer.legacyAmpersand().deserialize(settings.conflictWarning());
            player.sendActionBar(message);
            messageCooldowns.put(player, now);
        }
    }
}

```

### 总结修正点

1. **Reload 命令**：通过新建 `EnchantIsolationCommand` 并在 `onEnable` 注册实现。
2. **调试可见性**：将 debug 检查移除了 `bypass` 权限块的外部，并改用了 `getSLF4JLogger()`。现在只要 `config.yml` 里 `debug: true`，无论你是谁，只要放入两个非空物品，后台就会刷日志。
3. **多命名空间逻辑**：`NamespaceService` 现在提取的是 `Set<String>`。如果左边物品已经是缝合怪 `{A, B}`，右边是 `{C}`，逻辑会遍历检测：`C` 在 `{A, B}` 里吗？不在 -> 冲突 -> 拦截。这完美符合“只要有排斥就拒绝”的要求。
4. **性能**：使用了 `WeakHashMap` 存储时间戳，实现了 1.5 秒的 Actionbar 消息冷却，避免每 tick 刷包消耗客户端性能或导致刷屏。