# v1.0.0
### plan 1
Set up Maven Paper plugin scaffold with Java 21 and Paper API 1.21.10 snapshot pom.xml.
Added plugin manifest and default config with mode/debug/whitelist/message settings src/main/resources/paper-plugin.yml, src/main/resources/config.yml.
Implemented core plugin bootstrap and settings loading src/main/java/com/yourserver/enchantisolation/EnchantIsolation.java with mode parsing src/main/java/com/yourserver/enchantisolation/config/Mode.java and settings holder src/main/java/com/yourserver/enchantisolation/config/PluginSettings.java.
Added namespace utility for dominant-namespace detection and anvil decision logic src/main/java/com/yourserver/enchantisolation/service/NamespaceService.java.
Implemented anvil isolation and actionbar warning src/main/java/com/yourserver/enchantisolation/listener/AnvilListener.java.
Implemented enchanting-table sanitization for MIXED/STRICT modes src/main/java/com/yourserver/enchantisolation/listener/EnchantingListener.java.
Ignoring Maven build output .gitignore
### fix 1
修复了附魔书未被识别命名空间的问题：NamespaceService 现在会合并物品自身附魔与 EnchantmentStorageMeta 的 stored enchants，再判定主导命名空间，涵盖附魔书场景 NamespaceService.java:1-45.
### fix 2
NamespaceService 现在对物品类型为 AIR 的情况直接返回 null，合并普通附魔与附魔书的 stored enchants，并在 debug 模式下输出检测到的附魔数与主导命名空间 NamespaceService.java:1-68.
铁砧事件增加调试日志，打印左右物品的命名空间与当前模式，便于确认事件与配置生效 AnvilListener.java:34-56.
### fix 3
新增管理命令 /enchantisolation reload，注册于主类，重载后会刷新监听器引用 EnchantIsolation.java:7-52 EnchantIsolationCommand.java:1-34。
命令/权限声明更新，bypass 默认关闭，新增 enchantisolation.admin，并注册命令与别名 paper-plugin.yml:1-16。
命名空间服务支持合并普通附魔与存储附魔，提供集合式检测 getActiveNamespaces、checkConflict，保留原有接口以兼容附魔台逻辑 NamespaceService.java:1-144。
铁砧监听改为集合互斥判定，使用 SLF4J 输出调试，增加 1.5s Actionbar 频率限制，并支持 reload 更新设置 AnvilListener.java:1-96。
附魔台监听器支持 reload 刷新配置 EnchantingListener.java:1-47。
### feat 4
静默提示：冲突消息现在仅当 messages.conflict-warning 非空时才发送，允许通过把配置设为 "" 实现“只阻断、不提示” AnvilListener.java:84-98。
命令迁移：移除 paper-plugin.yml 的 commands 段，改用 Paper Brigadier + LifecycleEvents 注册 /enchantisolation (别名 ei)，支持热重载配置 paper-plugin.yml:1-11 EnchantIsolation.java:8-58 EnchantIsolationCommand.java:1-49。
命令权限：bypass 默认关闭，admin 仍为 op。
### feat 5
铁砧：玩家为 CREATIVE 或拥有 enchantisolation.bypass 时直接放行，不再拦截 AnvilListener.java:10-63。
附魔台：同样对 CREATIVE 或旁路权限跳过清洗 EnchantingListener.java:10-46。