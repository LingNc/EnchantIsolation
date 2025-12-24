# 附魔隔离 - EnchantIsolation

[English](README.md) | 简体中文

附魔隔离(EnchantIsolation) 是一个用于 Paper 服务器的轻量级插件，旨在防止来自不同数据包（Data Packs）的附魔叠加在同一件物品上，以确保游戏平衡。

## 核心功能
铁砧：当玩家尝试合并带有不同命名空间附魔的物品时，如果它们不在白名单内且互斥，插件将阻止合成。
附魔台：当附魔台随机生成多个附魔时，插件会自动清洗掉冲突的命名空间，确保结果只包含单一来源（或白名单）的附魔。
权限：处于创造模式的玩家将自动忽略所有隔离限制，或者给予`enchantisolation.bypass`权限。
白名单：可以配置允许特定命名空间（如 minecraft 原版或灵魂绑定类插件）与任何数据包附魔共存。

## 命令
命令前缀`/enchantisolation` 或者 `/ei`
| 选项    | 描述     |
| ------ | -------- |
|`reload`| 重载配置 |

## 权限
| 权限                          | 描述                           | 默认值  |
|-------------------------------|--------------------------------|---------|
| `enchantisolation.admin`      | 允许使用重载命令。             | `OP`    |
| `enchantisolation.bypass`     | 允许附魔隔离检查。             | `False` |

## 配置文件
```yaml
# EnchantIsolation 配置
settings:
  # MIXED: 允许 数据包 + 原版/白名单，但阻止 数据包 A + 数据包 B。
  # STRICT: 一旦物品带有非白名单的命名空间，则只能添加相同的命名空间（原版附魔将被阻止）。
  mode: MIXED
  # 在控制台打印详细的命名空间判定信息
  debug: false

# 被视为中立的命名空间（在 MIXED 模式下可以与任何来源共存）
whitelisted-namespaces:
  - "minecraft"

messages:
  # 当铁砧合成被阻止时显示的 Action Bar 提示
  conflict-warning: "&c[EnchantIsolation] 无法融合不同源的附魔！"
```

## 协议
本项目采用 MIT 许可证 © LingNc ❤️ 详见 [LICENSE](LICENSE) 文件。