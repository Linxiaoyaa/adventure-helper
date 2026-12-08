# 更新日志

## 1.3.2 — 2026-12-08

- 修复 Forge 启动时的致命异常：`ModLauncher service does not currently support retrieval of untransformed bytecode`。
- Mixin 目标筛选改用 ModLauncher 支持的字节码读取方式；此前的 `getClassNode(name, false)` 会在 Mixin 准备阶段直接抛出异常。
- 新增真实 Mixin 0.8.5 / ModLauncher 提供器兼容验证，复现旧异常并覆盖实体、两种指南针、无关类和缺失可选目标。
- 更新游戏内更新日志及安装说明。1.3.0 / 1.3.1 用户应移除旧 JAR 后升级。

## 1.3.1 — 2026-12-08

- 正式命名为 **冒险助手 / Adventure Helper**，作者 **Linxiaoyaa**。
- 建立独立开源仓库，采用 MIT 许可证，JAR 内附带许可证。
- 新增客户端命令 `/adventurehelper` 与 `/adventurehelper changelog`；兼容原有 `/luomuquhelp` 及其子命令。
- 更新游戏内名称、说明、模组列表与项目链接。
- 保留 `luomuqu_boss_damage` 模组 ID 和已有配置文件，无需迁移。
- 构建输出更名为 `adventure-helper-1.3.1.jar`，版本号统一读取 `mods.toml`。

## 1.3.0

- 新增游戏内使用说明和更新日志，提供中文、英文内容。
- 配置页增加阅读入口，并提供无需作弊权限的 `/luomuquhelp` 客户端命令。
- 支持自动换行、滚轮与滚动条、Page Up / Page Down、Home / End，以及 Esc 返回。

## 1.2.0

- 新增 Nature's Compass 和 Explorer's Compass 免作弊传送。
- 增加独立服务端配置 `allowTeleportWithoutCheats`，默认开启。
- 保留指南针自身的 `allowTeleport`、目标查找成功和持有物品检查。

## 1.1.0

- 新增可选右上角伤害转换提示和怪物信息，两个开关独立。
- 增加游戏内 HUD 设置、显示时长和垂直位置调整。
- 增加发给攻击者的服务端转换通知，以及断线和换世界时的状态清理。

## 1.0.0

- 发布独立 Forge 1.20.1 Boss 伤害兼容模组。
- 将符合条件的法术、枪械和远程来源转换为近战来源。
- 增加 Boss 名单、血条识别、包含 / 排除配置，强制排除训练假人。
- 对已转换的攻击适配灾变远距离限制，保留其他受伤判定。
