确实，在原版 Minecraft 中，创造模式（Creative Mode）本身就代表了“规则的超越者”。如果不检查权限节点，而是直接检查玩家的游戏模式，逻辑会更清晰，且免去了给管理员单独配置权限的麻烦——**只要开了创造，就自动获得“缝合怪”特权。**

以下是修改方案：我们将在拦截逻辑中加入 `player.getGameMode() == GameMode.CREATIVE` 的判断。

### 修改 1：铁砧监听器 (`AnvilListener.java`)

我们需要修改 `onPrepareAnvil` 方法开头的判断逻辑。

**文件位置**：`src/main/java/com/lingnc/enchantisolation/listener/AnvilListener.java`

```java
// 需要导入 GameMode
import org.bukkit.GameMode;

// ...

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        HumanEntity viewer = event.getView().getPlayer();

        // 修改点：检查 创造模式 OR 旁路权限
        if (viewer instanceof Player player) {
            boolean isCreative = player.getGameMode() == GameMode.CREATIVE;
            boolean hasBypassPerm = player.hasPermission("enchantisolation.bypass");

            // 如果是创造模式，或者拥有 bypass 权限，直接放行（return = 不拦截）
            if (isCreative || hasBypassPerm) {
                return;
            }
        }

        // 下面是原有的逻辑 ...
        AnvilInventory inventory = event.getInventory();
        // ...

```

### 修改 2：附魔台监听器 (`EnchantingListener.java`)

虽然创造模式下一般不怎么用附魔台（直接拿书了），但为了逻辑统一，建议这里也加上。这样创造模式下点附魔台也不会被清洗掉多余附魔。

**文件位置**：`src/main/java/com/lingnc/enchantisolation/listener/EnchantingListener.java`

```java
import org.bukkit.GameMode;

// ...

    @EventHandler
    public void onEnchantItem(EnchantItemEvent event) {
        Player player = event.getEnchanter();

        // 修改点：加入 GameMode 判断
        if (player != null) {
            boolean isCreative = player.getGameMode() == GameMode.CREATIVE;
            boolean hasBypassPerm = player.hasPermission("enchantisolation.bypass");

            if (isCreative || hasBypassPerm) {
                return; // 创造模式或有权限，不做任何清洗，保持原样
            }
        }

        // 下面是原有的逻辑 ...
        Map<Enchantment, Integer> enchantsToAdd = event.getEnchantsToAdd();
        // ...

```

### 核心变化总结

1. **无需配置权限**：现在你（或其他管理员）只要切换到创造模式 `/gamemode creative`，铁砧上的红色叉叉就会消失，你可以随意合并任何冲突的数据包附魔。
2. **生存模式管理员**：如果你在生存模式下（即使是 OP），如果没有明确给 `enchantisolation.bypass` 权限，你依然会被限制。这对于防止手滑破坏平衡很有用。
3. **普通玩家**：普通玩家无法切换创造模式，所以依然被死死防住。

这样改动后，体验就和原版机制完全一致了：**创造模式 = 无法无天**。