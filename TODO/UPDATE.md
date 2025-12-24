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