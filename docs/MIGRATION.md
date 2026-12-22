# 从灰度农夫乐事迁入森罗

仅针对灰度 `IOVEYOUMC0/Farmersdelight-Plugin` **1.0.3** 的默认数据结构。不是 PD / Paper’s Delight 或模组转换器。已经使用森罗的服务器按普通版本升级即可。

## 默认配置：双击迁移

适用于 **MC 26.3（DataVersion 5023） + CraftEngine 26.12 + 森罗 26.12.22 八插件默认联装**。其他安装组合、改过方块或物品配置的服务器，请用下方的自定义模板。

1. **停服备份。** 在旧服结束烹饪、收起煎锅、清空厨具并取走贵重物品。正常停服，完整备份所有世界、玩家、插件、CE 数据和缓存、外部数据库。另取一份世界副本操作，预留至少一份世界的磁盘空间。不要先用新插件打开旧世界。
2. **双击 [KFD-Migrate.jar](https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases/download/v26.12.22/KFD-Migrate.jar)**（[SHA-256](https://github.com/KaleidoscopePluginStudio/KaleidoscopeFarmersDelight_Plugin/releases/download/v26.12.22/KFD-Migrate.jar.sha256)）。用 Java 21 或更高版本打开，选含 `level.dat` 的世界副本目录，例如 `world`，点「开始迁移」。无需联网或安装脚本环境，**不要放进 `plugins/`**。
3. **验收新世界。** 成功后在同级得到 `world-KFD`。每个独立世界分别处理；不要混用不同时间点的数据。只在隔离测试服加载转换结果，用新版插件和配套资源包，不同时启用旧插件或旧资源包。检查旧数据包和附魔定义，确认 CE 已启用区块加载时恢复自定义方块。

没有待迁移数据时不会生成新目录。目标已存在、世界被占用、版本不匹配或检测到无法转换的数据时会停止。按提示在**旧插件测试副本**中处理，重新停服后再试。不要手改状态编号或清空 CE 缓存。

## 无桌面或自定义配置

没有桌面时，在工具所在目录运行：

```sh
java -jar KFD-Migrate.jar "world"
```

若目标插件组合或配置不同，先用空世界搭好与最终部署相同的独立目标服。等 CE 加载完成，在**目标服控制台**执行 `kfd migration-export`。把 `plugins/KaleidoscopeFarmersDelightPlugin/migration-target.tsv` 复制到工具旁，再运行：

```sh
java -jar KFD-Migrate.jar "world" --catalog "migration-target.tsv"
```

导出命令只生成模板，不迁移存档。模板不能用来跨 MC 数据版本升级；其他 MC 版本未经本次验证。

## 转换范围和回滚

- 处理 CE Linear v3 / MCA 和原版 MCA 中受支持的方块、柜篮、厨具、作物、盛宴和双格长垫，以及玩家背包、末影箱、实体和嵌套容器中的标准 NBT 物品。按目标定义重建物品，保留数量、槽位、改名、损耗和附魔等；非标准自定义组件不保证保留。
- 灰度洋葱阶段 `0/1/2/3` 对应 `0/2/4/7`。部分麦类、茎和普通蘑菇回到原版；短垫默认朝北，绳索需更新上方的钟才能重新绑定。
- 已通电的门、含水绳栅栏、拼接地毯、成对榻榻米方块、残缺长垫、苍白橡木柜、托盘、正在烹饪的厨锅、过量堆叠、未知映射和外部 `.mcc` 等会阻止转换。插件数据库、商店、邮件、进度、配方、权限和私有编码物品不在转换范围内，需另行处理。
- 切换前检查所有维度、柜篮库存、玩家物品、背刺、作物和长垫，停服重启后再核对一次。工具通过了按源格式构造的样本测试，不能替代真实存档验收。**回滚时停服并恢复同一时间点的整套原服备份，不要只换回旧 JAR。**
