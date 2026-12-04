# Hearth & Harvest v0.6.0 — 「烟火人间 × 负熵增强」架构与验收交付记录

## 1. 设计目标：以最少新增内容撬动最高沉浸度与秩序感

承接 v0.5.0 水产渔场闭环，本轮围绕 **场景化饮食风味、一桌成席社交仪式、烹饪锅动态视觉反馈、盲盒减挫软保底、地窖陈酿与桌面调味组合深度** 五大方向进行负熵增强：全量仅新增 **4 瓶高复用调味品**（创意物品总数 `434 -> 438`）与 **2 个数据组件**（`VINTAGE_TIER` / `SEASONING`），零换皮膨胀、全部配置项向后兼容。

## 2. 五大垂直交付模块

1. **模块 1 · 场景化状态效果体系（极高）**
   - 新增 6 个原版兼容 `MobEffect` 及 18×18 手绘像素图标：`SEA_STRIDE`（踏浪疾行）、`ANGLER_INSTINCT`（钓手直觉）、`HEARTH_WARMTH`（炉火暖意）、`VOID_GRACE`（虚空轻盈）、`ARTISAN_REACH`（巧手延伸）与 `HOMESTEAD_BANQUET`（家宴共鸣）。
   - 核心联动：`ReelTensionCalculator` + `FishingSessionManager` 直接消费 `ANGLER_INSTINCT` 扩大甜区并提升珍奇变体概率；`CulinaryMetadataCatalog` 完成海鲜 / 下界 / 末地 / 果园主题菜品映射；受 `HearthConfig.ScenarioEffectsConfig` 总开关与时长倍率统一控制。
2. **模块 2 · 一桌成席 / 家宴共鸣（极高）**
   - `TableBanquetService` 在直接食用 `PlatedDishBlock` 或 `PieBlock` 时扫描周围 `5×5`（`TABLE_SCAN_RADIUS = 2`）同高度餐桌，识别摆盘菜品、`FeastBlock` 大菜拼盘、派类及第三方 `#c:foods/edible_when_placed`。
   - 按菜品数、品类数与压轴主菜分为 `COZY_MEAL` / `HOMESTEAD_BANQUET` / `GRAND_FEAST`，延长现有 `COMFORT` / `NOURISHMENT`，向周边同伴共享 65% 暖意并触发 `CulinaryEvents.BANQUET_SHARED`。
3. **模块 3 · 动态烹饪锅汤底与分色蒸汽渲染（高）**
   - `BrothColorCalculator` 实现清汤到目标菜品主题色的渐进混合与状态可见性判定。
   - `CookingPotBlockEntity` 同步 `BrothColor` / `BrothDecile` 并通过 `activeMealStack()` 兼顾待盛取（`MEAL_SLOT`）与已出锅待取（`OUTPUT_SLOT`）；`CookingPotBlockEntityRenderer` 使用全 16×16 UV 齐平内沿汤面片渲染（严格内嵌 10×10 铸铁锅口），`CookingPotBlock` 发射菜品分色蒸汽粒子。
4. **模块 4 · 盲盒洗牌袋与软保底机制（高）**
   - `CollectionPityCalculator` + `AnglerJournalData.PityState`（向后兼容 `optionalFieldOf` Codec）为沉箱/宝匣提供 4 选不重复洗牌袋与未收集古物加权，为秘宝珠贝与珍奇鱼变体提供渐进式软保底与硬保底，捞渣箱优先补齐未解锁图鉴。
5. **模块 5 · 地窖陈酿 & 桌面调味 DataComponents（高）**
   - **地窖陈酿**：`KegBlockEntity` 在低温（CHILLY）环境中持续将酒饮熟成 `FRESH -> AGED -> RESERVE`，柔化微醺负效并增强暖意，`KegScreen` 绘制金色陈酿条与品阶提示。
   - **桌面调味**：新增 `chili_oil`、`garlic_herb_butter`、`honey_lemon_glaze`、`aged_fish_sauce`（4 贴图 + 5 配方 + 5 通用标签），支持工作台 `FoodSeasoningRecipe` 与餐桌右键直接淋汁，摆盘渲染 3 粒精致微光淋汁点缀与芳香粒子。

## 3. 验证命令、结果与可视化验收产物

| 验证项 | 命令 | 退出码 | 实测结果 |
| --- | --- | --- | --- |
| 离线单测 + 资源完整性 + JAR 打包 | `$env:JAVA_HOME='C:\Users\zrich\AppData\Local\Microsoft\RMCL-JDK\jdk-25.0.5+8'; .\gradlew.bat test jar` | `0` | **64 / 64** 测试通过（18 套件，0 失败，0 错误）；`build/libs/hearthharvest-0.6.0+26.3.jar` |
| 实机 Minecraft 26.3 Client GameTest | `$env:JAVA_HOME='C:\Users\zrich\AppData\Local\Microsoft\RMCL-JDK\jdk-25.0.5+8'; .\gradlew.bat runClientGameTest` | `0` | Phase 1–5 全部通过（50s），0 模组 WARN/ERROR，输出 `0011_hearthharvest-v06-pot-broth.png`、`0012_hearthharvest-v06-banquet-cellar.png` |
| 中英本地化与资源规范 | `ResourceIntegrityTest` + Client 启动日志 | `0` | `en_us.json` / `zh_cn.json` 各 **981 键**完全对齐，0 Fabric 翻译约定警告 |

- **可视化中文验收报告**：[docs/V0.6_ACCEPTANCE_REPORT.html](V0.6_ACCEPTANCE_REPORT.html)（自包含 Base64 截图、像素资产预览、实机缺陷根因修复表与点击放大灯箱）。

## 4. 已知未覆盖边界与人工验收门禁

- **多人同伴暖意共享**：单人集成服务器 GameTest 已验证单人触发家宴共鸣与事件广播，双玩家实体同桌接收 65% 共享暖意需多人联机实测（共享时长数学契约已由 `TableBanquetCalculatorTest` 覆盖）。
- **第三方模组摆盘联动**：`#c:foods/edible_when_placed` 识别分支已完成编译与标签接入，尚未在挂载第三方厨房模组的整合包中实机联调。
- **发布状态**：已完成版本号升级至 `0.6.0+26.3` 并合入本地 `main` 分支。
