## v1.0.0
Set up Maven Paper plugin scaffold with Java 21 and Paper API 1.21.10 snapshot pom.xml.
Added plugin manifest and default config with mode/debug/whitelist/message settings src/main/resources/paper-plugin.yml, src/main/resources/config.yml.
Implemented core plugin bootstrap and settings loading src/main/java/com/yourserver/enchantisolation/EnchantIsolation.java with mode parsing src/main/java/com/yourserver/enchantisolation/config/Mode.java and settings holder src/main/java/com/yourserver/enchantisolation/config/PluginSettings.java.
Added namespace utility for dominant-namespace detection and anvil decision logic src/main/java/com/yourserver/enchantisolation/service/NamespaceService.java.
Implemented anvil isolation and actionbar warning src/main/java/com/yourserver/enchantisolation/listener/AnvilListener.java.
Implemented enchanting-table sanitization for MIXED/STRICT modes src/main/java/com/yourserver/enchantisolation/listener/EnchantingListener.java.
Ignoring Maven build output .gitignore
