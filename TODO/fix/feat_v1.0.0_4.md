### 修复方案：允许“静默拦截”

我们不需要把这个功能绑定到 debug 开关上，而是修改逻辑：**如果配置文件里的消息为空，就不发送。**

请修改 **`AnvilListener.java`** 中的发送逻辑。

#### 修改后的代码片段 (`AnvilListener.java`)

找到 `sendRateLimitedMessage` 方法（或者你刚才通过代码直接写在 `onPrepareAnvil` 里的部分），改为如下逻辑：

```java
    private void sendRateLimitedMessage(Player player) {
        String msgConfig = settings.conflictWarning();

        // 核心修改：如果配置文件里是空的，或者只有空格，直接不发，静默拦截
        if (msgConfig == null || msgConfig.trim().isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        Long lastTime = messageCooldowns.get(player);

        // 冷却检查
        if (lastTime == null || (now - lastTime) > COOLDOWN_MS) {
            Component message = LegacyComponentSerializer.legacyAmpersand().deserialize(msgConfig);
            player.sendActionBar(message);
            messageCooldowns.put(player, now);
        }
    }

```

#### 对应的配置修改 (`config.yml`)

告诉你的用户（或者你自己），如果不想看提示，就把这一行改成空字符串：

```yaml
messages:
  # 如果不想给玩家发送 Actionbar 提示，请将双引号内留空，例如 ""
  conflict-warning: ""
  # 原默认值: "&c[EnchantIsolation] 无法融合不同法术源的附魔！"

```

### 总结

这样改动后：

1. **Debug 模式**：只控制后台控制台是否刷屏详细日志（给开发者看）。
2. **静默模式**：通过把消息设为空，玩家在铁砧操作时只会看到结果栏变空（红叉），不会收到文字骚扰。
3. **灵活性**：如果未来你想加提示了，改一下配置重载即可，不需要改代码。

**原因简述**：
你正在使用 Paper 专属的 **`paper-plugin.yml`**（新标准），而不是传统的 `plugin.yml`（旧标准）。
在 Paper 的新插件标准中，**不再支持**在 YAML 文件中注册命令（即 `commands:` 这一段代码在 `paper-plugin.yml` 中是无效且非法的）。

因此，当你调用 `getCommand("enchantisolation")` 时，服务器告诉你：“我根本不知道这个命令的存在”，所以抛出了错误。

---

### 修复方案：拥抱 Paper API (推荐)

既然你使用了 `paper-plugin.yml`，就应该使用 Paper 提供的现代 API (`BasicCommand` 和 `LifecycleManager`) 来注册命令。这比旧的 Bukkit 方式性能更好且支持异步。

请按顺序执行以下 **3 个步骤**：

#### 步骤 1：清理 `paper-plugin.yml`

删除 `paper-plugin.yml` 中的 `commands` 部分。只保留基础信息和权限。

**文件：`plugin/src/main/resources/paper-plugin.yml**`

```yaml
name: EnchantIsolation
version: '1.0.0'
main: com.lingnc.enchantisolation.EnchantIsolation
api-version: '1.21'
permissions:
  enchantisolation.bypass:
    description: 允许绕过附魔隔离检查。
    default: false
  enchantisolation.admin:
    description: 允许重载插件配置。
    default: op
# 注意：commands 部分已彻底删除

```

#### 步骤 2：改造命令类 (`EnchantIsolationCommand.java`)

我们需要将它从旧的 `CommandExecutor` 升级为 Paper 的 `BasicCommand`。

**文件：`plugin/src/main/java/com/lingnc/enchantisolation/command/EnchantIsolationCommand.java**`

```java
package com.lingnc.enchantisolation.command;

import com.lingnc.enchantisolation.EnchantIsolation;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.Collections;

// 1. 改为实现 BasicCommand
public final class EnchantIsolationCommand implements BasicCommand {
    private final EnchantIsolation plugin;

    public EnchantIsolationCommand(EnchantIsolation plugin) {
        this.plugin = plugin;
    }

    // 2. 实现 execute 方法 (替代 onCommand)
    @Override
    public void execute(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        CommandSender sender = stack.getSender();

        if (!sender.hasPermission("enchantisolation.admin")) {
            sender.sendMessage(Component.text("Permission denied.", NamedTextColor.RED));
            return;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            plugin.reloadPluginSettings();
            sender.sendMessage(Component.text("EnchantIsolation configuration reloaded.", NamedTextColor.GREEN));
            return;
        }

        sender.sendMessage(Component.text("Usage: /enchantisolation reload", NamedTextColor.YELLOW));
    }

    // 3. (可选) 实现 tab 补全建议
    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack stack, @NotNull String[] args) {
        if (args.length == 0 || args.length == 1) {
            return Collections.singletonList("reload");
        }
        return Collections.emptyList();
    }
}

```

#### 步骤 3：在主类中注册命令 (`EnchantIsolation.java`)

在 `onEnable` 中使用 `LifecycleEventManager` 进行注册。

**文件：`plugin/src/main/java/com/lingnc/enchantisolation/EnchantIsolation.java**`

```java
package com.lingnc.enchantisolation;

import com.lingnc.enchantisolation.command.EnchantIsolationCommand;
import com.lingnc.enchantisolation.config.PluginSettings;
import com.lingnc.enchantisolation.listener.AnvilListener;
import com.lingnc.enchantisolation.listener.EnchantingListener;
import com.lingnc.enchantisolation.service.NamespaceService;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class EnchantIsolation extends JavaPlugin {
    // ... 变量保持不变 ...
    private PluginSettings settings;
    private NamespaceService namespaceService;
    private AnvilListener anvilListener;
    private EnchantingListener enchantingListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // 初始化放在最前，因为命令注册可能立刻需要用到 plugin 实例
        reloadPluginSettings();

        // ---------------------------------------------------------
        // 新的命令注册方式 (Paper 1.21+)
        // ---------------------------------------------------------
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            final Commands commands = event.registrar();
            commands.register(
                "enchantisolation",             // 命令名称
                "EnchantIsolation 主命令",       // 描述
                List.of("ei"),                  // 别名 (Aliases)
                new EnchantIsolationCommand(this) // 命令处理类
            );
        });
        // ---------------------------------------------------------

        // 初始化监听器
        this.anvilListener = new AnvilListener(this, namespaceService, settings);
        this.enchantingListener = new EnchantingListener(this, namespaceService, settings);

        getServer().getPluginManager().registerEvents(anvilListener, this);
        getServer().getPluginManager().registerEvents(enchantingListener, this);

        getSLF4JLogger().info("EnchantIsolation enabled. Mode: {}", settings.mode());
    }

    // ... 下面的代码保持不变 ...
    public void reloadPluginSettings() {
        reloadConfig();
        this.settings = PluginSettings.fromConfig(getConfig());
        this.namespaceService = new NamespaceService(settings);

        if (anvilListener != null) {
            anvilListener.updateSettings(settings, namespaceService);
        }
        if (enchantingListener != null) {
            enchantingListener.updateSettings(settings, namespaceService);
        }

        getSLF4JLogger().info("Configuration reloaded.");
    }

    // ...
}

```