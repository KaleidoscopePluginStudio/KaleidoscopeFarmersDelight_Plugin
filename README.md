<p align="center">
  <img src="docs/assets/banner.jpg" alt="森罗物语 · 农夫乐事" width="100%" />
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/actions/workflows/ci-release.yml"><img src="https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/actions/workflows/ci-release.yml/badge.svg" alt="CI" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases"><img src="https://img.shields.io/github/v/release/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin?logo=github&label=Release&color=1bd96a" alt="Release" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases"><img src="https://img.shields.io/github/downloads/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/total?logo=github&label=Downloads&color=6366f1" alt="Downloads" /></a>
  <img src="https://img.shields.io/badge/Paper%20%2F%20Folia-1.21.1%E2%80%9326.3-orange" alt="Paper & Folia 1.21.1-26.3" />
  <img src="https://img.shields.io/badge/CraftEngine-26.12%2B-4c8bf5" alt="CraftEngine 26.12+" />
  <img src="https://img.shields.io/badge/License-MIT-blue" alt="License MIT" />
  <a href="https://qun.qq.com/universal-share/share?ac=1&authKey=rzHoizd0h%2BAuWJN7lwcG3o2ieMDa9maHpgJz%2FdN%2FHTm4il746sC%2FbXaWkqIcxLhv&busi_data=eyJncm91cENvZGUiOiI3MTM3NDc0NDMiLCJ0b2tlbiI6IlpJUnY3aDJqZG5nQW1wb1dTQ0NRQ1ZzeFdWTU9ORTZxS0JmWXNKa0kveDh0a2JKc1Q4TjdnaE1UbjJkTHAyejgiLCJ1aW4iOiI0MzQ5NTAxNzkifQ%3D%3D&data=dQuaM0mZNOJwbKHC59aPMnwt1lSEKDOqkdczg9aPVj1FAbnVqHm-IXs5e0Lc6XUWayEUNTlsURh2ZSFG4_76NA&svctype=4&tempid=h5_group_info"><img src="https://img.shields.io/badge/QQ%20%E4%BA%A4%E6%B5%81%E7%BE%A4-713747443-12B7F5?logo=tencentqq&logoColor=white" alt="QQ 交流群 713747443" /></a>
</p>

<p align="center">
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases"><img src="https://img.shields.io/badge/%E4%B8%8B%E8%BD%BD%E5%8F%91%E5%B8%83%E7%89%88-2563eb?style=flat" alt="下载发布版" /></a>
  <a href="https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin"><img src="https://img.shields.io/badge/%E6%A0%B8%E5%BF%83%E5%8E%A8%E6%88%BF%E6%A1%86%E6%9E%B6-64748b?style=flat" alt="核心厨房框架" /></a>
  <a href="https://www.minebbs.com/resources/kaleidoscope-farmer-s-delight.19458/"><img src="https://img.shields.io/badge/MineBBS-64748b?style=flat" alt="MineBBS" /></a>
  <a href="https://www.mcmod.cn/class/2026.html"><img src="https://img.shields.io/badge/MC%E7%99%BE%E7%A7%91-64748b?style=flat" alt="MC百科" /></a>
  <a href="https://modrinth.com/mod/farmers-delight"><img src="https://img.shields.io/badge/Modrinth-64748b?style=flat" alt="Modrinth" /></a>
  <a href="https://github.com/vectorwing/FarmersDelight"><img src="https://img.shields.io/badge/%E4%B8%8A%E6%B8%B8%E6%BA%90%E7%A0%81-64748b?style=flat" alt="上游源码" /></a>
</p>

---

## 简介

本项目（`KaleidoscopeFarmersDelightPlugin` / `kaleidoscope_farmersdelight`）基于 **CraftEngine `26.12+`** 与 **`kaleidoscope-lib`（API 18）** 打造，将经典模组 **[Farmer's Delight（农夫乐事）](https://github.com/vectorwing/FarmersDelight)**（`v1.3.4`，MIT License）的厨具、沃土农作、佳肴盛宴与建筑装饰完整迁移至 **Paper / Folia** 服务端，并与森罗厨房（`KaleidoscopeCookeryPlugin`）深度双向互通。

玩家仅使用原版客户端配合服务端资源包即可零门槛直连体验；如需原版级状态效果 HUD、方块注视卡片与精确方块选框同步，可选装统一客户端增强模组。

## 核心特性

- **完整厨具与仓储体系**：炉灶（6 格灶面炙烤）、厨锅（6 格食材 + 容器槽 + 盛出交互界面与手持容器直盛）、煎锅（块态煎烤 + 手持武器击退）、砧板（105 条切配与拆解配方，支持工具立插与时运加成）、木篮与竹篮（6 方向物品吸附 + 27 格仓储）、12 种木质橱柜（27 格仓储与开关门动画）。
- **农业、堆肥与沃土生态**：有机堆肥（8 阶段环境加速腐熟为沃土）、沃土与防踩踏沃土耕地（加速上方作物生长与催生蘑菇菌落）、棕/红蘑菇菌落（剪刀采收）、卷心菜、洋葱、番茄藤（可攀爬绳索）、水稻与稻穗，以及 8 种野生作物世界生成与农民/流浪商人交易扩展。
- **美食、派、盛宴与自定义效果**：收录 **184 件**正式版物品及 **19 件**扩展物品（4 种可切分派、6 种多份盛宴、汤羹、主菜、饮品、宠物粮），内置 `Nourishment`（滋养）与 `Comfort`（舒适）自定义状态效果及原版炖菜滋养联动，全面接入统一状态效果 HUD。
- **建筑与低状态开销画布告示牌**：绳索（持绳右键向下续接、潜行按面放置、潜行空手从底端回收、攀爬、24 格内拉响正上方的钟）、安全网（防摔弹跳）、草捆与稻捆（80% 摔落减伤）、绳栅栏与栅栏门、画布地毯、榻榻米，以及全 17 色立式/墙面/悬挂/墙挂画布告示牌（34 套 CraftEngine 家具零方块状态开销，支持铁砧编辑文本、染料变色、荧光墨囊与蜜脾涂蜡）。
- **森罗厨房深度双向互通**：农夫菜刀与厨房砧板互通、农夫炉灶可加热厨房炒锅与高汤锅、稻米、卷心菜↔生菜等食材别名互通（两种番茄不再互替），所有厨锅、砧板与炙烤配方统一接入 `/kcrecipe` 与 `/kfdrecipe`。
- **村庄堆肥小屋**：平原、雪原、热带草原、沙漠和针叶林村庄的房屋池分别加入权重 5、3、4、3、4 的官方模板。只影响新生成区域，并非每村必有。`features.village-compost` 在重启时读取。
- **背刺 I–III**：五种农夫刀可在附魔台获得，也可以在铁砧上使用附魔书。不会把承载刀具的普通原版剑也加入匹配范围。默认从背后攻击时伤害为 1.4、1.6、1.8 倍。
- **摆放与食用**：右键普通方块放下煎锅、派或盛宴，右键容器仍优先交互。原版南瓜派也能摆放；洋葱右键耕地种植。对空气长按可直接吃南瓜派或洋葱。派与盛宴需要稳固台面，砧板也可放在有中心支撑的方块上。
- **种植与厨锅**：洋葱与卷心菜需要耕地或沃土耕地。厨锅左侧六格投料，点击绿皮书查看食谱，返回可继续操作原锅。火焰表示热源，箭头显示进度；右上为锅内菜肴，下方左槽放盛菜容器、右槽取成品。食谱中的容器和副产物随客户端语言显示。

### 画布告示牌、绳栅栏与物品分类

- 普通画布告示牌落在方格中心，按 16 个方向吸附；点墙面时贴墙，不再随点击高度漂移。悬挂式点方块底面时垂挂，完整底面通常为四向双链，潜行或中心支撑时使用 16 向合链；点侧面时横梁朝支撑方块伸入。手持悬挂牌点已有悬挂牌底部可以续挂，点墙挂横梁末端可以横向延伸。拆除支撑、活塞移动、爆炸、燃烧或树叶消失后按事件复查相邻牌，不为每块牌增加逐刻任务。支撑脱落遵守方块掉落规则。
- **默认家具模式**：放置成功后自动打开铁砧输入，使用 `|` 换行，取消可保留空白牌。空白牌或颜色、发光状态未改变时不消耗染料与墨囊。旧版已自由摆放的牌不会强制移动，需重新摆放才能获得新对齐。
- **家具牌快捷编辑**：在支持虚拟告示牌的 Paper / Folia 1.21.6+ 上，手持原版羽毛右键已有家具牌，用原版四行界面编辑，羽毛不消耗。涂蜡锁定、染色与发光仍生效。无需开启下面的原生方块模式，不新增方块状态，也不会把旧牌转换为方块。原文过长时仍使用铁砧。
- **可选原生模式**：使用 CraftEngine 26.12.2+ 并更新其 `default_templates`，停服备份后在插件 `config.yml` 顶层设置 `native-canvas-signs: true`，重启并重新生成、下发资源包。若自定义过 `configuration/item/items.yml`，先核对 `.new`。17 种配色的立式、贴墙、悬挂和墙挂共增加 1,904 个服务端方块状态，请先确认容量。新牌使用原版四行双面编辑器，支持含水和续挂；已有家具牌和文字不迁移，仍可正常编辑。CE 26.12.3 的原生牌不提供家具模式的染色、发光、涂蜡。世界中还有原生牌时不要关闭该选项、删除默认模板或降级 CE。
- 绳栅栏和关闭的绳栅栏门高 1.5 格，门打开后可通行。借用 CE 已映射的诡异木栅栏门 `powered=true,in_wall=false` 中四个方向/开关组合，不新增逻辑状态。原版端按主轴预测碰撞，端点、拐角和交叉口的横向宽度可能与细绳不同；增强端会同步精确连接形状。其他资源包若也占用这些载体，需先排除冲突。
- 在 `/ce` 打开农夫乐事，203 件自定义物品与原版南瓜派按用途分为 19 类，南瓜派列在甜品中。普通和悬挂式画布告示牌分列，各含 17 色。厨具、刀具、收纳、种植、食材、主食、汤菜、甜品与盛宴等分别列出。

### 储液、烹饪与玩家进度（API 18）

- **陶制储液罐 `jug` / 玻璃储液罐 `glass_jug`**：每罐 16,000 mB，只存一种液体。右键装入或取出整份；上方漏斗输入、下方漏斗输出，空手可取回卡在槽位的物品。生存模式正常挖掘后保留罐内液体，槽中物品另行掉落。玻璃罐显示液面和颜色。使用 `/kfd recipes jug` 查看当前可用容器。
- 手持空罐潜行右键可从支持的设备抽取，手持有液体的罐则向设备注入。通常一次 1,000 mB，高汤锅每份纯糖浆 250 mB。收集到瓶装糖浆后可通过罐子倒回空锅，再用水果串裹糖。带有额外品质、年份、改名等数据的物品拒绝转换。自定义分装见 `configuration/fluid_containers.yml`，不要求 FluidCore。
- 新增六种果蔬和蘑菇箱、三种储物袋、鸡蛋盒、导热托盘、苍白橡木橱柜、铜刀和四种生熟串。箱袋和蛋盒支持九合一和拆回；苍白橡木柜合成需要 MC 1.21.4+，铜刀低于 1.21.9 使用石剑底材。手持生串，或主手煎锅、副手食材，靠近热源对空右键开始炙烤；离开热源或换手会取消。
- 原版进度页含 21 个进度。`/kfd journal` 按取得过的成品筛选配方，不影响普通浏览器；`/kfd stats` 查询切配、厨锅直盛、品尝大厨菜肴和手动存取次数。可选 PlaceholderAPI 变量：`%kfd_cuts%`、`%kfd_servings%`、`%kfd_meals%`、`%kfd_transfers%`，仅在线玩家所属区域线程提供。
- 管理员可用命令编辑独立配方；以下为示例，末尾执行 `/ce reload all` 后生效。同名配方重写，`disable` 保留定义，`enable` 恢复。文件位于 CE 包 `configuration/recipe/editor/`，不会修改内置配方。

```text
/kfd edit pot fruit_tea kaleidoscope_farmersdelight:apple_cider 1 minecraft:glass_bottle 200 minecraft:apple minecraft:honey_bottle
/kfd edit board slices kaleidoscope_farmersdelight:tomato 1 knife minecraft:apple
/kfd edit board slices disable
/kfd edit board slices enable
```

### 设备运行与保存

无食材、无进度、无人查看且没有出餐变化的厨锅会自动休眠。开锅时唤醒，有食材时仍检测热源；关界面不影响烹饪。制作中保存配方标识与进度，变更配方后不会沿用其他菜的进度。配方和制作开关重载后重新匹配。篮子仍按每 8 刻尝试吸物，关闭库存时也会通知存档。炉灶和煎锅只在空置时休眠。

## 从灰度或 Pro 迁移

**已有森罗服务器只需成套升级，不要运行转换器。** 从灰度 1.0.3 或 Pro 1.3.0 迁入时，请使用与 27.1.2 配套的独立 `KFD-Migrate.jar`。在目标空服控制台运行 `kfd migration-export`，按实际部署导出模板，仅在停服世界副本上操作。旧版 v26.12.22 工具不支持 Pro。部分 FluidCore v1 储罐可转换，自定义配方、历史统计、成就及外部数据库不会自动导入。

[查看迁移指南：准备、命令、流体兼容范围、验收与回滚](docs/MIGRATION.md)

## 状态与升级

- 朝向修复使用展示模型旋转，不改存档状态编号。炉灶、厨锅、橱柜正面朝向放置者；篮口朝向视线反方向，稻草捆按点击面定轴。更新时请同步替换方块配置、展示物品和资源包（含厨锅字体），重新生成并让客户端加载新包。厨锅保留旧版库存键，无需转换已有存档。

- 为适配 CE 26.12.2 的属性接口，12 种橱柜改用内置布尔属性，保留四向 `open=false` 的旧键，额外预留 48 个 `open=true` 键。默认共 564 个状态。开关动画由库存查看者驱动，不再通过换方块开关。旧版打开状态在重新加载时归为关闭，库存存储格式不变。CE 保留历史键，不要删缓存或据此下调服务器容量。
- 绳子和绳栅栏在打包时合并连接模型。请用同版本完整 JAR 或外置资源包，重启并更新客户端资源包。若修改过托管文件，请对照 `.new` 合并方块、物品、画布家具和分类配置，并同步模型、语言与 `blockstates/warped_fence_gate.json`。
- 仅限目标服控制台：CE 加载完成后执行 `kfd migration-export`，输出当前 Minecraft DataVersion、有效方块状态和物品模板至插件目录下 `migration-target.tsv`。只导出定义，不读取或改写世界，不会自动迁移。

## 依赖与安装

| 依赖项 | 类型 | 版本要求 | 说明 |
| --- | --- | --- | --- |
| [CraftEngine](https://github.com/Xiao-MoMi/craft-engine) | **必需前置** | `26.12+` | 自定义方块、物品与资源包核心框架 |
| [KaleidoscopeCookery_Plugin](https://github.com/KaleidoscopePluginStudio/KaleidoscopeCookery_Plugin) | **必需前置** | **与本插件同版本**（`kaleidoscope-lib` API 18+） | 森罗物语厨房核心插件，提供共享库与厨具双向互通 |
| [KaleidoscopeClientEnhanced_Mod](https://github.com/KaleidoscopePluginStudio/KaleidoscopeClientEnhanced_Mod) | 可选增强 | MC `1.21–26.3` | 统一 Fabric 客户端增强模组（状态效果 HUD、方块注视卡片与精确选框同步，无需 Fabric API） |

**安装方式（二选一）**：

1. **完整版（推荐，开箱即用）**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases) 下载 `KaleidoscopeFarmersDelightPlugin-<版本>.jar`（内置 CraftEngine 资源包），与上述必需前置一同放入 `plugins/` 重启即可。
2. **精简版 + 外置资源包**：从 [Releases](https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases) 同版本下载 `KaleidoscopeFarmersDelightPlugin-<版本>-slim.jar` 与 `KaleidoscopeFarmersDelightPlugin-<版本>-resourcepack.zip`，将 `-slim.jar` 放入 `plugins/`，并将资源包直接解压至 `plugins/CraftEngine/resources/`（压缩包内已自带 `kaleidoscope_farmersdelight/resourcepack/` 目录前缀），随后执行 `/ce reload all`。

> 多款森罗插件联装时，建议在 `plugins/CraftEngine/config.yml` 中将 `block.serverside-blocks` 调至 `16000` 及以上并冷启动（已有更高值请勿下调）。

## 常用指令、权限与配置

- **指令**：
  - `/kfd status|recipes|give|reload`：查看模块状态、列出配方、发放物品或重载配置。
  - `/kfdrecipe`（亦集成于厨房核心 `/kcrecipe` / `/kcfood`）：打开农夫乐事专属食谱浏览器（厨锅烹煮、砧板切配、炉灶与熔炼炙烤）。
- **权限**（默认 `op`）：
  - `kaleidoscope_farmersdelight.recipe.browse`：浏览农夫乐事配方（若已向玩家组授予厨房全局 `kaleidoscopecookery.recipe.browse.all` 则自动继承）。
  - `kaleidoscope_farmersdelight.admin`：使用 `/kfd` 管理子命令。
- **配置文件**（`plugins/KaleidoscopeFarmersDelightPlugin/`）：
  - `config.yml`：控制 `features.*`（`food-effects`、`vanilla-soup-nourishment`、`wild-crop-worldgen`、`village-compost`、`knife-scavenging`、`villager-trades`、`cookery-interop`、`rich-soil-boost`）、`passives.*`（沃土加速概率、堆肥腐熟概率、背刺首级加成，后续每级追加首级的一半）、`metrics` 与 `update-checker`。
  - `items.yml`、`effects.yml`、`recipes.yml`：首次加载 CraftEngine 后自动生成，分别控制单件物品、食用效果与配方开关；修改后执行 `/ce reload all` 生效。
- **数据包**：不支持 Paper 数据包自动发现的旧版本请按启动日志手动安装 `.generated/enchantment-data.zip`、`.generated/village-data.zip` 和 `.generated/advancement-data.zip`，之后完整重启。更新旧服的资源包后也要让客户端重新下载。
- **运行时开关与兼容边界**：
  - `config.yml` 的 `features.knife-scavenging` 同时控制草/灌木稻草掉落以及猪、疣猪、鸡、牛的刀具战利品。
  - `kaleidoscope_farmersdelight:backstabbing` 遵循厨房核心的 `features.custom-enchantments` 与 `enchantments.yml` 快照；关闭后保留已有附魔数据，但不再产生背刺加成。
  - 厨锅 GUI 禁止 shift-click、数字键换位、副手换位和双击收集写入受控槽位；请使用普通点击放入食材和合法容器。

## 版本与构建

- **运行要求**：Minecraft **`1.21.1–26.3`**（Paper / Folia）、Java **21+**（构建使用 **JDK 25**，统一输出 Java 21 `major 65` 字节码）。
- **对标上游版本**：`Farmer's Delight` **`1.3.4`**（MIT License）。
- **本地构建**：
  ```sh
  ./gradlew build -PserverDir=/path/to/initialized-26.3-server
  ```
  - Windows 请使用 `gradlew.bat`，构建产物位于 `build/libs/`；传入 `-PincludeResourcePack=false` 可构建不含资源包的精简版 JAR。
  - 独立构建前需在本地 Maven 仓库安装同版本 `net.kaleidoscope:kaleidoscope-lib` 与 `net.kaleidoscope:kaleidoscope-cookery`。

## 版权、许可与致谢

- **服务端移植维护**：[KaleidoscopePluginStudio](https://github.com/KaleidoscopePluginStudio)（`MineSunshineOne`）
- **原版模组与版权归属**：[**Farmer's Delight（农夫乐事）**](https://modrinth.com/mod/farmers-delight) · 作者：`vectorwing` · [上游源码](https://github.com/vectorwing/FarmersDelight) · [MC百科 #2026](https://www.mcmod.cn/class/2026.html)
- **许可协议**：上游模组资源、数值与玩法设计采用 **`MIT License`**，完整许可证见 [`licenses/FARMERS_DELIGHT_MIT.txt`](licenses/FARMERS_DELIGHT_MIT.txt)。
