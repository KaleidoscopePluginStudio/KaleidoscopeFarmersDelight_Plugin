# 森罗物语：农夫乐事（KaleidoscopeFarmersDelightPlugin）

基于 CraftEngine 26.11 与 `kaleidoscope-lib`（API 14）打造的 [Farmer's Delight](https://github.com/vectorwing/FarmersDelight)（v1.3.4，MIT License）完整移植附属插件，全面支持 Paper / Folia 与 Minecraft `1.21.1–26.3`，并与森罗厨房（`KaleidoscopeCookeryPlugin`）深度双向互通。

## 核心特性

- **完整厨具与仓储**：炉灶（6 格灶面炙烤）、厨锅（6 格食材 + 容器槽 + 盛出交互界面与手持容器直盛）、煎锅（块态煎烤 + 手持武器击退）、砧板（105 条切配与拆解配方，支持工具立插与时运加成）、木篮与竹篮（6 方向物品吸附 + 27 格仓储）、11 种木质橱柜（27 格仓储与开关门动画）。
- **农业、堆肥与沃土生态**：有机堆肥（8 阶段环境加速腐熟为沃土）、沃土与防踩踏沃土耕地（加速上方作物生长与催生蘑菇菌落）、棕/红蘑菇菌落（剪刀采收）、卷心菜、洋葱、番茄藤（可攀爬绳索）、水稻与稻穗，以及 8 种野生作物世界生成。
- **美食、派、盛宴与自定义效果**：完整收录 184 件农夫乐事物品与 303 条配方（4 种可切分派、6 种多份盛宴、汤羹、主菜、饮品、宠物粮），内置 `Nourishment`（滋养）与 `Comfort`（舒适）自定义状态效果，接入统一 HUD 与原版炖菜联动。
- **建筑与低状态开销画布告示牌**：绳索（向下续接、攀爬、拉响钟声）、安全网（防摔弹跳）、草捆与稻捆（80% 摔落减伤）、绳栅栏与栅栏门、画布地毯、榻榻米、全 17 色立式/墙面/悬挂/墙挂画布告示牌（34 套 CraftEngine 家具零方块状态开销，支持铁砧编辑文本、染料变色、荧光墨囊与蜜脾涂蜡）。
- **森罗厨房双向互通**：农夫菜刀与厨房砧板互通、农夫炉灶可加热厨房炒锅与高汤锅、番茄/稻米/卷心菜↔生菜等食材别名互通，所有厨锅与砧板配方统一接入 `/kcrecipe` 与 `/kfdrecipe`。

## 许可证与致谢

- 上游模组资源、数值与玩法设计源自 [vectorwing/FarmersDelight](https://github.com/vectorwing/FarmersDelight)（MIT License），完整许可证见 [licenses/FARMERS_DELIGHT_MIT.txt](licenses/FARMERS_DELIGHT_MIT.txt)。

## 运行时开关与兼容边界

- `config.yml` 的 `features.knife-scavenging` 同时控制草/灌木稻草掉落以及猪、疣猪、鸡、牛的刀具战利品。
- `kaleidoscope_farmersdelight:backstabbing` 遵循厨房核心的 `features.custom-enchantments` 与 `enchantments.yml` 快照；关闭后保留已有附魔数据，但不再产生背刺加成。
- 厨锅 GUI 禁止 shift-click、数字键换位、副手换位和双击收集写入受控槽位；请使用普通点击放入食材和合法容器。
- 当前本地目录尚未绑定已存在的公开 GitHub 仓库；发布前必须先创建并推送 `KaleidoscopeFarmersDelight_Plugin`，再将根仓库接入为正式子模块。
