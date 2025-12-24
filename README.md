# EnchantIsolation

English | [简体中文](README_zh.md)

EnchantIsolation is a lightweight plugin for Paper servers, designed to prevent enchantments from different Data Packs from being stacked on the same item to ensure game balance.

## Core Features
Anvil: When players attempt to combine items with enchantments from different namespaces, the plugin will prevent the merger if they are not whitelisted and are mutually exclusive.
Enchanting Table: When the enchanting table randomly generates multiple enchantments, the plugin automatically sanitizes conflicting namespaces, ensuring the result contains enchantments from a single source (or whitelist) only.
Permissions: Players in Creative Mode will automatically bypass all isolation restrictions, or by granting the `enchantisolation.bypass` permission.
Whitelist: Configurable to allow specific namespaces (such as vanilla minecraft or soulbound plugins) to coexist with any data pack enchantments.

## Commands
Command prefix `/enchantisolation` or `/ei`
| Option | Description |
| ------ | ----------- |
|`reload`| Reload configuration |

## Permissions
| Permission | Description | Default |
|------------|-------------|---------|
| `enchantisolation.admin` | Allows usage of the reload command. | `OP` |
| `enchantisolation.bypass` | Allows bypassing enchantment isolation checks. | `False` |

## Configuration
```yaml
# EnchantIsolation Configuration
settings:
  # MIXED: Allows Data Pack + Vanilla/Whitelist, but blocks Data Pack A + Data Pack B.
  # STRICT: Once an item has a non-whitelisted namespace, only the same namespace can be added (Vanilla enchantments will be blocked).
  mode: MIXED
  # Print detailed namespace judgment info to console
  debug: false

# Namespaces considered neutral (can coexist with any source in MIXED mode)
whitelisted-namespaces:
  - "minecraft"

messages:
  # Action Bar warning shown when anvil synthesis is blocked
  conflict-warning: "&c[EnchantIsolation] Cannot merge enchantments from different sources!"

```

## License

This project is licensed under the MIT License © LingNc ❤️ See the [LICENSE](LICENSE) file for details.
