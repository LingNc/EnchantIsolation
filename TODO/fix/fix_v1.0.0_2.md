通过分析你的日志和描述，我发现了 **两个核心问题**。

1. **逻辑漏洞**：你上传的 `plugin_context.md` 代码结构显示，`NamespaceService` 很可能**仍然没有**处理“附魔书”的特殊元数据（Stored Enchants）。这就是为什么原版剑（读取到了 Enchants）和附魔书（读取不到 Enchants，被当做白板）可以合并的原因。
2. **调试无输出**：`debug: true` 没有生效，或者事件被过早拦截。

请直接使用下面**修正后的两个核心类代码**替换你项目中的文件。

### 1. 核心修复：NamespaceService.java

**问题原因**：之前的代码只读了 `item.getEnchantments()`。对于附魔书，这个 Map 是空的！附魔书的附魔存储在 `EnchantmentStorageMeta` 中。

请**完全替换** `src/main/java/com/lingnc/enchantisolation/service/NamespaceService.java`：

```java
package com.lingnc.enchantisolation.service;

import com.lingnc.enchantisolation.config.PluginSettings;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.Map;

public class NamespaceService {

    private final PluginSettings settings;

    public NamespaceService(PluginSettings settings) {
        this.settings = settings;
    }

    public String getDominantNamespace(ItemStack item) {
        // 1. 基础检查
        if (item == null || item.getType() == Material.AIR || !item.hasItemMeta()) {
            return null;
        }

        // 2. 获取所有附魔（合并 普通附魔 和 附魔书存储附魔）
        Map<Enchantment, Integer> allEnchants = new HashMap<>(item.getEnchantments());
        ItemMeta meta = item.getItemMeta();

        // 关键修复：如果是附魔书，必须读取 StoredEnchants
        if (meta instanceof EnchantmentStorageMeta storageMeta) {
            if (storageMeta.hasStoredEnchants()) {
                allEnchants.putAll(storageMeta.getStoredEnchants());
            }
        }

        // 3. 调试输出（如果开启）
        if (settings.debug()) {
            System.out.println("[EnchantIsolation DEBUG] Checking Item: " + item.getType());
            System.out.println("[EnchantIsolation DEBUG] Enchants found: " + allEnchants.size());
        }

        // 4. 遍历寻找主导命名空间
        for (Enchantment enchant : allEnchants.keySet()) {
            String ns = enchant.getKey().getNamespace();

            // 排除白名单（如 minecraft, soulbound_enchantment 等）
            if (!settings.whitelistedNamespaces().contains(ns)) {
                if (settings.debug()) {
                    System.out.println("[EnchantIsolation DEBUG] Found Dominant Namespace: " + ns);
                }
                return ns;
            }
        }

        return null; // 属于原版或白名单
    }
}

```

### 2. 调试增强：AnvilListener.java

**问题原因**：如果不输出日志，你无法知道是 Config 没读取对，还是事件没触发。我在入口处加了强制检查。

请**完全替换** `src/main/java/com/lingnc/enchantisolation/listener/AnvilListener.java`：

```java
package com.lingnc.enchantisolation.listener;

import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.service.NamespaceService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;

public class AnvilListener implements Listener {

    private final NamespaceService service;
    private final PluginSettings settings;

    public AnvilListener(NamespaceService service, PluginSettings settings) {
        this.service = service;
        this.settings = settings;
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        // 1. 确保有物品
        ItemStack left = event.getInventory().getItem(0);
        ItemStack right = event.getInventory().getItem(1);

        if (left == null || right == null) return;

        // 2. 获取命名空间
        String nsLeft = service.getDominantNamespace(left);
        String nsRight = service.getDominantNamespace(right);

        // 3. 调试日志 (在控制台验证是否触发)
        if (settings.debug()) {
            System.out.println("--- Anvil Event Triggered ---");
            System.out.println("Left Item Namespace: " + (nsLeft == null ? "vanilla/none" : nsLeft));
            System.out.println("Right Item Namespace: " + (nsRight == null ? "vanilla/none" : nsRight));
        }

        // 4. 冲突判定逻辑
        if (nsLeft != null && nsRight != null) {
            // 如果两边都有数据包归属，且归属不同
            if (!nsLeft.equals(nsRight)) {
                // 阻止合成
                event.setResult(null);

                // 给正在操作的玩家发个 actionbar 提示
                if (event.getView().getPlayer() != null) {
                    event.getView().getPlayer().sendActionBar(
                        Component.text(settings.conflictWarning()).color(NamedTextColor.RED)
                    );
                }

                if (settings.debug()) {
                    System.out.println(">> CONFLICT DETECTED! Result set to null.");
                }
            }
        }
        // 5. 严格模式逻辑 (如果需要)
        else if (settings.mode() == com.lingnc.enchantisolation.config.Mode.STRICT) {
            // 如果左边有数据包附魔，右边是 null (原版)，在严格模式下也禁止
            if (nsLeft != null && nsRight == null) {
                event.setResult(null);
            }
        }
    }
}

```

### 3. 至关重要的配置检查

你提到控制台没有 debug 输出，这通常是因为**配置文件没有正确更新**。请按照以下步骤操作：

1. **停止服务器**。
2. 进入服务器文件夹：`plugins/EnchantIsolation/`。
3. 打开 **`config.yml`**。
4. **强制修改**为：
```yaml
settings:
  mode: MIXED
  debug: true  # 必须是 true

whitelisted-namespaces:
  - "minecraft"
  # 注意：如果 soulbound 附魔不希望被隔离，请确认它的 namespace 是什么
  # 如果它是 soulbound_enchantment:soulbound，则不需要填在这里（默认隔离）
  # 如果填在这里，它将可以打在任何物品上。

messages:
  conflict-warning: "&c[EnchantIsolation] 无法融合不同法术源的附魔！"

```


5. **保存文件**并启动服务器。

### 总结

你之前的测试失败是因为代码把**附魔书**当成了**白板物品**（因为没有读取 `StoredEnchants`），所以系统认为那是“原版/无属性物品”，在混合模式下允许合并。

应用上述 `NamespaceService.java` 的修复后，它就能正确识别出附魔书属于 `nova_structures`，从而触发互斥。