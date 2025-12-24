# 插件开发需求文档：EnchantIsolation (附魔隔离)

## 1. 项目概述 (Project Overview)

* **项目名称**：EnchantIsolation
* **核心目标**：在 Paper 服务器中实现基于**命名空间 (Namespace)** 的附魔互斥机制。
* **背景**：服务器安装了多个提供自定义附魔的数据包（Data Packs）。为了防止玩家将不同数据包的强力附魔叠加在同一件装备上破坏平衡，我们需要强制隔离不同来源的附魔，同时保留原版附魔的兼容性。

## 2. 核心逻辑 (Core Logic)

插件需遵循 **“单一来源原则 (Single Source of Truth)”**：

1. **阵营判定**：物品上存在的第一个非原版（Non-Vanilla）附魔决定了该物品的“阵营”（即所属的 Namespace）。
2. **排他性**：一旦物品属于“阵营 A”，它将拒绝接受来自“阵营 B”的附魔。
3. **原版中立**：默认情况下，原版 (`minecraft`) 附魔被视为中立，可与任何阵营共存（可配置）。
4. **内部规则优先**：插件仅处理**跨命名空间**的冲突。同一命名空间内的冲突（如数据包自带的“锋利”与“亡灵杀手”互斥）由原版游戏机制或数据包自身规则处理，插件不予干预。

## 3. 功能需求详情 (Functional Requirements)

### 3.1 铁砧机制 (Anvil Mechanics) - **优先级：高**

监听 `PrepareAnvilEvent`，对合成结果进行干预。

* **输入**：
* `LeftItem` (目标物品)
* `RightItem` (牺牲物品 或 附魔书)


* **逻辑流程**：
1. 提取 `LeftItem` 的主导命名空间 (`NS_Left`)。
2. 提取 `RightItem` 的主导命名空间 (`NS_Right`)。
3. **冲突判定**：
* 若 `NS_Left` 和 `NS_Right` 均存在且均不为 `minecraft`。
* 且 `NS_Left` != `NS_Right`。
* **结果**：判定为冲突。

4. **冲突处理**：
* `event.setResult(null)`：禁止合成（输出格为空）。
* (可选) 向玩家发送 Actionbar 或聊天栏提示：“&c无法融合不同流派的魔法！”。

* **特殊情况**：
* 如果 `LeftItem` 为纯净（无附魔或仅原版），`RightItem` 为 `datapack_A`，则允许合成（物品从此归属 `datapack_A`）。


### 3.2 附魔台机制 (Enchanting Table Mechanics) - **优先级：中**

我们在附魔台这里的防守重点，并不是“防止把 B 包附魔打在 A 包物品上”（因为物品本来就是干净的），而是你所说的 “防止附魔台一次性随机出了 A 包和 B 包的组合拳”。
在 Minecraft 中，当你点击附魔台的某一个选项（例如 30 级附魔）时，它可能会同时给你 2~4 个附魔。如果这几个附魔分别来自不同的数据包，就会产生“缝合怪”。

* **逻辑流程**：
1. 玩家操作：放入一把白板剑，点击 30 级附魔。
2. 系统生成：系统随机生成了一个附魔组合，例如：
   - datapack_a:flame_sword (A包)
   - datapack_b:ice_aspect (B包)
   - minecraft:unbreaking (原版)
3. 插件拦截 (EnchantItemEvent)：
   - 插件扫描这个列表。
   - 发现存在多个非原版 Namespace (datapack_a 和 datapack_b)。
4. 决策（清洗逻辑）：保留排名第一的 Namespace（或随机选一个），剔除其他的。
   - 决定保留 A 包。
   -  删除 datapack_b:ice_aspect。
5. 最终结果：物品获得了 datapack_a:flame_sword + minecraft:unbreaking。


### 3.3 祛魔台 (Grindstone)

* 无需特殊处理。祛魔后物品附魔清空，命名空间锁自动解除，物品恢复“自由身”。

## 4. 配置文件需求 (Configuration)

文件路径：`plugins/EnchantIsolation/config.yml`

```yaml
# EnchantIsolation 配置文件

settings:
  # 模式选择
  # MIXED: 混合模式（推荐）。允许 数据包A + 原版附魔。拒绝 数据包A + 数据包B。
  # STRICT: 严格模式。一旦拥有 数据包A 的附魔，则无法再打上 原版附魔。
  mode: MIXED

  # 调试模式 (在后台打印详细的附魔判定日志)
  debug: false

# 命名空间白名单
# 在此列表中的命名空间将被视为“中立”，可以与任何数据包共存（类似 minecraft 原版）
# 例如一些提供纯辅助功能（如灵魂绑定）的插件或数据包
whitelisted-namespaces:
  - "minecraft"
  - "global_utility"
  - "soulbound"

# 消息提示 (支持颜色代码)
messages:
  conflict-warning: "&c[EnchantIsolation] 无法融合不同法术源的附魔！"

```

## 5. 技术实现建议 (Technical Notes)

给开发者的具体实现提示：

1. **API 版本**：Paper API 1.20+ (支持 1.21 新附魔组件)。
2. **获取命名空间**：
使用 `Enchantment#getKey()#getNamespace()` 获取附魔的命名空间字符串。
3. **主导命名空间获取方法 (`getDominantNamespace`)**：
编写一个 Helper 方法，遍历 ItemStack 上的所有 Enchantment。返回第一个**不在白名单中**的 Namespace。如果都在白名单中，返回 `null` 或 `"minecraft"`。
4. **性能优化**：
`PrepareAnvilEvent` 触发频率较高，请避免在监听器中进行复杂的数据库查询或IO操作，仅进行内存中的字符串比对。
5. **元数据 (PDC) 能够简化逻辑吗？**
* *不需要*。直接动态读取附魔列表即可，不需要给物品贴额外的 PersistentDataContainer 标签，这样能兼容玩家通过命令或其他手段获取的已有物品。



## 6. 验收标准 (Acceptance Criteria)

1. **测试用例 A (冲突)**：
* 物品 A 有 `datapack_fire:burn`。
* 附魔书 B 有 `datapack_ice:freeze`。
* **结果**：铁砧无法合并。


2. **测试用例 B (兼容)**：
* 物品 A 有 `datapack_fire:burn`。
* 附魔书 B 有 `minecraft:unbreaking`。
* **结果**：在 MIXED 模式下可以合并。


3. **测试用例 C (同源)**：
* 物品 A 有 `datapack_fire:burn`。
* 附魔书 B 有 `datapack_fire:explode`。
* **结果**：可以合并（除非数据包自身定义了冲突）。


4. **测试用例 D (附魔台)**：
* 拿着一把已有 `datapack_A` 附魔的剑去附魔台。
* **结果**：预览选项中不应出现 `datapack_B` 的附魔。
这是一个为您定制的详细 **EnchantIsolation 插件实施计划书**。

---

# 项目实施计划书：EnchantIsolation (v1.0.0)

## 1. 项目概况

* **项目名称**：EnchantIsolation (附魔隔离)
* **核心功能**：基于命名空间（Namespace）隔离不同数据包的附魔，防止跨数据包的附魔兼容，维护游戏平衡。
* **运行环境**：Paper Server 1.21.10+
* **开发语言**：Java 21 (Minecraft 1.20.6+ 强制要求)
* **构建工具**：Maven 或 Gradle (推荐 Kotlin DSL)

---

## 2. 阶段一：环境搭建与依赖配置 (预计耗时：1小时)

此阶段的目标是建立一个能正确编译 Paper 1.21.10 代码的工程。

### 2.1 构建配置

根据您提供的最新版本信息，请在项目的构建文件中添加以下内容。这是基于 Paper API 的标准引用方式。

**如果使用 Maven (`pom.xml`):**

```xml
<project>
  <properties>
      <java.version>21</java.version>
      <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
  </properties>

  <repositories>
    <repository>
      <id>papermc</id>
      <url>https://repo.papermc.io/repository/maven-public/</url>
    </repository>
  </repositories>

  <dependencies>
    <dependency>
      <groupId>io.papermc.paper</groupId>
      <artifactId>paper-api</artifactId>
      <version>1.21.10-R0.1-SNAPSHOT</version>
      <scope>provided</scope>
    </dependency>
  </dependencies>

  <build>
    <plugins>
      <plugin>
        <groupId>org.apache.maven.plugins</groupId>
        <artifactId>maven-compiler-plugin</artifactId>
        <version>3.13.0</version>
        <configuration>
          <release>21</release>
        </configuration>
      </plugin>
    </plugins>
  </build>
</project>

```

### 2.2 插件描述文件 (`paper-plugin.yml`)

Paper 1.19+ 开始推荐使用 `paper-plugin.yml` 替代旧的 `plugin.yml` 以获得更好的类加载性能。

```yaml
name: EnchantIsolation
version: '1.0.0'
main: com.yourserver.enchantisolation.EnchantIsolation
api-version: '1.21'
permissions:
  enchantisolation.bypass:
    description: 允许管理员绕过附魔隔离限制
    default: op

```

---

## 3. 阶段二：核心逻辑开发 (预计耗时：3-5小时)

本阶段将利用 Paper Event API 实现核心拦截逻辑。

### 3.1 工具类封装 (`NamespaceUtils`)

在 1.21 中，附魔是基于 **Registry (注册表)** 的。我们需要正确提取 Key。

* **功能**：提取物品上第一个“非白名单”的命名空间。
* **代码思路**：
```java
public String getDominantNamespace(ItemStack item, List<String> whitelist) {
    if (item == null || !item.hasItemMeta()) return null;

    // 1.21+ 写法：直接遍历 Enchantment Map
    for (Enchantment enchant : item.getEnchantments().keySet()) {
        // 获取命名空间，例如 "minecraft" 或 "datapack_a"
        String ns = enchant.getKey().getNamespace();

        if (!whitelist.contains(ns)) {
            return ns; // 发现一个霸权命名空间，立即返回
        }
    }
    return null; // 仅含白名单附魔或无附魔
}

```



### 3.2 铁砧互斥逻辑 (`AnvilListener`)

这是本插件的核心。

* **监听事件**：`PrepareAnvilEvent`
* **逻辑流**：
1. 获取 `Inventory` 中的 `FirstItem` 和 `SecondItem`。
2. 调用 `NamespaceUtils` 分别获取两者的命名空间 `NS_1` 和 `NS_2`。
3. **判定**：
* 如果 `NS_1` 和 `NS_2` 都不为 `null` (意味着两者都属于某个特定数据包)。
* 且 `!NS_1.equals(NS_2)` (两者不属于同一个包)。


4. **执行**：`event.setResult(null)` (设置结果为空，阻止合并)。
5. **反馈**：为了用户体验，可以考虑通过 Paper 的 `Component` API 发送 Actionbar 提示（需防刷屏）。



### 3.3 附魔台互斥实现方案 (Enchanting Table Isolation)
原问题：PrepareItemEnchantEvent 无法完全控制由随机种子生成的额外附魔（Secondary Enchants）。 新方案：使用 EnchantItemEvent 进行最终结果清洗。
```java
@EventHandler
public void onEnchantItem(EnchantItemEvent event) {
    Map<Enchantment, Integer> enchantsToAdd = event.getEnchantsToAdd();

    // 1. 寻找“主导”命名空间 (Dominant Namespace)
    // 规则：列表中的第一个非原版、非白名单的命名空间，即被认定为本次附魔的“主导阵营”
    String dominantNamespace = null;

    for (Enchantment enchant : enchantsToAdd.keySet()) {
        String ns = enchant.getKey().getNamespace();
        if (!isWhitelisted(ns)) { // 如果不是 minecraft 或 白名单
            dominantNamespace = ns;
            break; // 找到了，锁定它！
        }
    }

    // 如果全是原版附魔，或者没有非白名单附魔，则无需干预，直接 return
    if (dominantNamespace == null) return;

    // 2. 清洗列表 (Sanitize)
    // 移除所有与“主导命名空间”不一致的附魔
    // 使用 Iterator 安全删除
    Iterator<Map.Entry<Enchantment, Integer>> iterator = enchantsToAdd.entrySet().iterator();
    while (iterator.hasNext()) {
        Map.Entry<Enchantment, Integer> entry = iterator.next();
        String currentNs = entry.getKey().getKey().getNamespace();

        // 允许：原版附魔 OR 白名单附魔 OR 与主导命名空间一致的附魔
        boolean isAllowed = isWhitelisted(currentNs) || currentNs.equals(dominantNamespace);

        if (!isAllowed) {
            // 冲突！检测到这里混入了其他数据包的附魔，删除之。
            iterator.remove();
            // 可选：记录日志 "Removed conflict enchant: " + entry.getKey().getKey()
        }
    }

    // 此时 enchantsToAdd 已经被修改，Paper 会将修改后的 Map 应用到物品上
}
```


---

## 4. 阶段三：测试与验证 (QA)

基于 `paper-docs-dev.md` 中的标准，建议在本地搭建测试服。

### 4.1 测试环境准备

1. 启动一个 Paper 1.21.10 服务器。
2. **关键步骤**：你需要安装至少两个带有自定义附魔的数据包。
* 如果找不到现成的，可以使用简单的测试插件注册两个虚拟附魔，例如 `testpack_a:shine` 和 `testpack_b:darkness`。



### 4.2 验收清单

| 测试场景 | 操作 | 预期结果 |
| --- | --- | --- |
| **纯净合并** | 铁砧：原版剑 + 原版书 | ✅ 成功 |
| **同源合并** | 铁砧：A包剑 + A包书 | ✅ 成功 |
| **异源冲突** | 铁砧：A包剑 + B包书 | ❌ **结果栏为空 (阻止)** |
| **混合兼容** | 铁砧：A包剑 + 原版书 | ✅ 成功 (混合模式下) |
| **附魔台污染** | 附魔台：放入已含A包附魔的剑 | 👁️ 预览中仅出现 A包或原版附魔 |
| **无损祛魔** | 砂轮：祛魔后的A包剑 | ✅ 变回无属性，可接受B包附魔 |

---

## 5. 阶段四：部署与文档

### 5.1 配置文件 (`config.yml`)

```yaml
# 允许与任何数据包共存的命名空间列表
whitelist:
  - "minecraft"
  - "veinminer" # 示例：连锁挖矿

# 模式: MIXED (推荐, 允许数据包+原版) / STRICT (严格, 仅允许单一来源)
mode: "MIXED"

debug: false

```

### 5.2 交付物

1. `EnchantIsolation-1.0.0.jar`
2. `README.md` (包含安装说明和配置解释)

### 5.3 开发者注意事项 (基于 Paper Docs)

* **不要使用 NMS**：1.20.5+ 后 NMS 映射变动频繁，且 Paper API 已经提供了足够的 Enchantment/Key 支持，请完全依赖 `paper-api` 编写。
* **Adventure API**：1.21 中发送消息请使用 `Component.text("消息").color(NamedTextColor.RED)`，不要使用旧版的 `ChatColor`。