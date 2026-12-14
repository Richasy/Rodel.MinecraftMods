# Terra Vista

Minecraft **26.3 / 26.4 · Fabric · Java 25** 主世界地形模组。基于 FreeTerraForged 数值地形引擎，专注以长期生存为目标的 **完美世界**：在有水、有林、有开阔地的地方定居，沿河或翻过山口还能发现另一片生活圈。盆地、湖中小岛和火山是偶遇的地标，不是每个出生地的配置清单。「生态岛」指连贯的地方风貌，不要求四面环海。

这是独立的 **alpha** 项目，不是 TerraForged 官方更新。保留原始数值算法不等于 Minecraft 26.3 与旧版 1.20.1 能生成逐方块相同的世界。

## 安装与开启

| Minecraft | Fabric Loader | Fabric API | JAR (relative to `terravista/`) |
|---|---|---|---|
| 26.3 | 0.19.5+ | 0.162.0+26.3 or newer for 26.3 | `mc263\build\libs\terravista-0.2.0-alpha.28+26.3.jar` |
| 26.4 | 0.20.1+ | 0.169.2+26.4 or newer for 26.4 | `build\libs\terravista-0.2.0-alpha.28+26.4.jar` |

入口：**单人游戏 → 创建新的世界 → 世界 → 世界类型 → 完美世界**。这是新建世界菜单中唯一的 Terra Vista 模式；原版世界类型不变。右侧 **自定义** 可编辑参数、查看真实算法的 2D/3D 预览，以及保存、载入 JSON 或导出世界数据包；重置按钮恢复“完美世界”，不再轮换八套旧预设。

| 世界类型 | 预设 ID | Y 范围 |
|---|---|---|
| 完美世界 | `terravista:perfect_world` | -64…319 |

**52 群系深度优化、桌山台地地貌与流域雨影（alpha.28）。** 扩展主世界至 52 个定制生态群系（涵盖喀斯特桌山、彩岩方山台地、温带海岸雨林、冰原冻土、秋色枫橡林、金叶白杨林、古橡密林、岩岸潮池与峡谷绿洲等），引入大陆尺度的区域桌山/方山台地（`TablelandRelief`）与山脉雨影及多河段耦合排水计算；同步完成全 52 群系深度优化——通过 10 组 FTF 模板树与 35 组定制 `terravista:trees_*` 冠层实现 52 套互不重复且全原版 11 阶段无环的植被配置，补全全部 52 个群系的背景音乐、保留洞穴情绪的环境音效、21 个群系的氛围粒子与干旱雾距，完善 MC 26.3 暖/冷生物变种标签、去重刷怪表与结构标签，将地表材质涂绘覆盖至全部 42 个陆地群系并柔化植物区系边界与林缘冠层过渡。

**火山岛地表硫磺喷泉收束与洞穴根系防误救（alpha.27）。** 修复 `SurfacePlacementClassifier` 在主世界（`minecraft:overworld`）将 `RootSystemFeature`（`rooted_sulfur_spring`、`rooted_azalea_tree`）误判为常规洞穴表面装饰并全列强救、导致地表硫磺喷泉被放大 30–50 倍的缺陷；同步将 v6 裂谷火山岛（`RIFT_SHIELD`）地底 `minecraft:sulfur_caves` 收束至火山岩核区（保留完整地下硫磺洞穴与硫磺池，不再铺满外围草甸与林地下方），并在 `entranceVersion >= 6` 下校准地表硫磺喷泉采样与确定性地热喷口间距门控，使火山岛地表仅在火山口与裂谷岩区零星点缀少数硫磺泉，避开草甸、森林、海岸、出生点与步入式洞廊。

**孤岛海岸水文修复与自然沙滩岸带（alpha.26）。** 修复 Minecraft 26.3 `NoiseBasedAquifer` 因 `preliminary_surface_level` 未对齐原版下界偏移（`adjustSurfaceLevel(+8)`）导致的浅海与海湾误判干洞、露出 `Y=55..61` 干草地及 1 格厚挡水堤坝缺陷，并为狭窄海峡/峡湾补充海洋柱水位保护；同步抬升 v6 孤岛近岸滩肩，使 `shore>=3` 稳定高于海平面（实心顶面 `Y>=63`），并拓宽非悬崖/非火山岬角岸段的自然沙滩带，保留海蚀拱门、岩岸海蚀洞与 v0–v5 旧存档兼容性。

**海蚀孤岛、深层连通矿洞与河岸稳态（alpha.25）。** 新建孤岛使用 `world.properties.islandLandformVersion=5`：在保持各档位海岛尺度与低沙岛低矮轮廓的前提下，增加背风浅湾、迎风岬角、近岸礁岩与可划船进入的岩岸海蚀洞，崖壁按倾角呈现石灰岩、方解石、安山岩、玄武岩等岩层分层，出生点兼顾干地视线与主岛洞口距离，群岛模式中的邻岛自动呈现不同海岸风貌。

新建“完美世界”与孤岛启用 `caves.entranceVersion=5`：主岛与大陆的步入式洞廊末端衔接干燥可步行的螺旋降坡，直达带天然石柱与放射分支的深层大洞，并与深层 3D 噪声洞自然连通（保留底部基岩层完整）；外露洞壁按高度分层暴露矿脉（浅层偏煤、铜、铁，深层增加金、青金石、红石、钻石与少量粗矿块）。洞口与上层洞廊点缀稀疏荧光地衣（废弃矿口附悬灯），并对天然洞穴地面启用局部敌对生物密度限流，减少初入矿洞与孤岛地底的怪物扎堆，同时保留深层挑战，不影响地表夜晚、刷怪笼、试炼大厅与玩家用圆石等方块搭建的刷怪塔。

同步修复河岸在平滑滤波后局部低于河面导致的侧溢问题，并约束枯叶（`minecraft:leaf_litter`）等易冲刷地表植物避开直接临水格，避免生成阶段河岸大量冲落枯叶；湖泊继续沿用 `shorelineVersion=1`，不会重建悬空湖墙。已保存的 v0–v4 完整预设仍按各自记录的版本号生成。

**Island relief and villages (alpha.24).** New island starts use `world.properties.islandLandformVersion=4`. Size changes the footprint, not a requirement to have a mountain. Sand keys retain low dunes, heath, flowering clearings and wet hollows; shields rise around their crater, and sea cliffs rise on the exposed side. Folded ridges keep their peaks, including the approved medium island on seed `-6879726259017187849`. There is still a walk-in cave on the main island; a limestone sinkhole needs a suitable high shoulder.

With structures enabled, an island may contain a native village. Vanilla still rolls the location, biome, pieces and residents. For a rolled village in the starting-island area, the generator checks the terrain beneath its actual lots and rejects a layout on water or excessive slopes. No village is guaranteed, relocated or injected, the island spawn does not seek villagers, and there is no new GUI option. **Try seed `60`, large single island:** a low island with an inhabited village near `X=95, Z=-849`. [Map, structures-off control and review notes](artifacts/island-settlements/index.html). Full presets saved with versions 0-3 keep their existing generation rules; use a fresh world for the example.

**Scenic survival islands (alpha.23).** Alpha.23 islands use `world.properties.islandLandformVersion=3`. Each size tier has 45% longer horizontal axes, giving roughly twice the usable land rather than just stretching a single mountain. The seed's dune shore, volcanic apron, sea cliff or folded ridge remains recognizable; a localized highland adds room for meadow, woodland, exposed summit and streamside habitats. A suitable dry shoulder can contain a collapsed limestone hollow with a gallery in its uphill wall. It is not guaranteed on every seed, and it is not a preset menu of landmarks.

The customization screen now exposes only the starting landform and, for islands, size and layout. Seed, reset, 2D/3D terrain or biome preview, zoom and center remain available. Drag a 2D preview to pan or a 3D preview to rotate; JSON save/load and data-pack export are behind **Preset files**. Full saved presets still work; the removal of low-level GUI controls does not remove the stored generation settings.

Version 0/1/2 full presets retain their saved footprint and relief. Missing `islandLandformVersion` still decodes as 0. Built-in preset references can use updated definitions in newly generated chunks; do not upgrade an explored island expecting its existing terrain to change. The main-island cave guarantee remains separate from the optional hollow, and satellites do not receive their own guarantee. Late pools, springs and obstructive cave columns are excluded only where their footprint intersects one of these walking strips, not from the entire island or cave biome. See the [actual chunk survey and validation boundaries](artifacts/scenic-islands/index.html).

**孤岛丘脊（alpha.22）。** 丘脊岛由高低不一的峰头、连接峰头的山口和逐级下降的支脊组成。两侧支脊长短不同，较长的一侧会在山腰再分叉。alpha.22 新建孤岛使用 `world.properties.islandLandformVersion=2`；已有完整预设仍按保存的版本生成。[测试存档的同种子区块对照与参考实现](artifacts/island-ridge/README.md)

**新建与重开选址（alpha.21）。** 挑选生活圈和村庄候选时只采样地表群系，不为远处的备选位置生成侵蚀地形。最终仍检查原版村庄起点并由游戏选择安全落脚处。不改地形生成、已有存档的出生点或 World Reroll 的删档规则。

**沿水而居（alpha.20）。** 生活圈反复、稀疏地分布在大陆的可居住低地，不是只修饰出生点。沿原有河网和溢流湖盆选址，在同一地区留下可耕的缓地、草甸和有方向的林缘；盆地、湖岸、河流平原和火山山麓各有不同的地表组合。适合的大湖偶尔让一段原本淹没的浅脊露出水面，岛外保留水道，不抬高湖面，也不另外增加火山密度。

默认大陆开局会优先在生活圈内选安全干地。开启「生成结构」时，会在有限范围内优先选靠近原生有人村庄的位置；不移动村庄、不额外召唤村民。没有合适村庄时仍可以定居，关闭结构不会偷放聚落。独立的「孤岛生存」、手动出生点及旧完整预设保留原开局规则。`world.properties.livingRegionVersion=1` 启用本版；缺省为 0。推荐新建存档；引用内置预设的旧档不会搬家，新区块与已生成区域可能有接缝。见[两个家园与一座真实湖心岛](artifacts/living-regions/index.html)。

**连续山坡（alpha.19）。** 参照 McMeddon 的 Ixellior 和 Laneriom 实际存档：主脊和鞍部仍有起伏，但在已经沿同一方向持续爬升的山腰，支脊间距更宽，短距离反复升降更少。没有移植地图、提高全世界的山地比例或改动排水。完整预设中 `terrain.general.mountainReliefVersion=2` 启用新版，显式 `1` 保留 alpha.18，缺省 `0` 保留更早山形。[参考图来源、剖面标准与两个种子的实际区块对照](artifacts/map-calibration/index.html)。

**大陆山系（alpha.18）。** 原有山带仍是山带，平原不变成高原。两侧都下落的分水岭形成起伏的主脊和较低的鞍部；山腰的支脊和浅沟顺着坡降延伸，陡峭的岩肩与碎石沟保留不同的地表。山脊不参与重算河网，河床、湖泊溢流口和出生主岛仍沿用原有地势。借鉴 Tectonic、Terralith 和 Terratonic 的山形与坡面层次，不要求安装它们，也不生成逐方块相同的世界。

[种子 9251：两版真实区块的同视角山形对照](artifacts/mountain-ranges/index.html)。建议新建「完美世界」体验。完整旧设置缺少 `terrain.general.mountainReliefVersion` 时按 `0` 保留旧山形；引用内置预设的旧存档继续探索时，新旧区块可能产生接缝。

**海岛生存：** 选「完美世界」→「自定义」→「开局地形：孤岛生存」，再选 **主岛大小（小／中／大）** 与 **岛屿布局（独岛／群岛）**。群岛有一座出生主岛和 2–4 座更小的邻岛，各有自己的地貌和排水，中间留出能行船的海峡。规模取决于种子及所选档位，不保证固定的方块数。远处仍是普通完美世界，不会把整张地图切碎。

**风貌不点选（alpha.17）。** 岛不再统一顶着一座椭圆山。种子可以生成低矮弯曲的沙岛，有宽滩、平行低沙脊和背海低地；也可以生成带塌陷火山口和裂隙侧翼的休眠盾状火山、迎浪面陡而背面留湾的海蚀岛，或有支脊和鞍部的丘陵岛。不同尺度的扰动改变岬角、海湾、脊线和坡面粗糙度，不在每个方块上撒噪声。火山地貌不额外生成地表岩浆池。[三个新世界实景、同种子通洞记录与地貌参考](artifacts/home-island-caves/index.html)。

**主岛至少有一个步入式矿洞。** 先沿用主岛上通过判定的普通山洞；没有才按本岛水位、坡向和覆岩规划入口、曲廊和洞室。低沙岛优先向已有低地形下缓降，不为藏洞专门造高山。只对出生主岛保底，不在每座邻岛开口，也不向矿洞增发矿脉、木料或宝箱。它是天然可采掘洞穴，不保证是原版废弃矿井。`entranceCaveProbability` 继续控制普通洞口的机会，主岛保底独立于这次抽签。

**树种不能点选。** 普通林地、草甸和岩岸构成主体。一个起始海域只抽一次：分别有 1/8 的机会尝试一小片原版樱花林或杨树林，其余不尝试；地形不合适也不硬放。樱花偏排水好的坡肩，杨树偏溪旁低地。即使有五座岛，也不是五次独立抽取。杨树林沿用 26.3 原版斑驳森林的红橙黄叶、落叶和木材配方。[alpha.16 林地实景](artifacts/island-groups/index.html)。

专用服务器新档可用 `level-type=terravista:survival_island`，默认中型独岛；自定义时可导出数据包。完整 JSON 中 `world.properties.startingIslandSize` 可取 `small/medium/large`，`islandLayout` 可取 `single/archipelago`。alpha.15 已启用孤岛的完整 JSON 缺少新字段时保持中型独岛及原有林地；未启用孤岛的仍是常规世界。旧版 `spawnType=ISLANDS` 的含义不变。

自定义设置通过该世界自己的数据包应用，维度高度也随存档持久化。JSON 默认保存在实例的 `config\terravista\presets`。导出的数据包仍需要安装 Terra Vista。

专用服务器创建新存档前可设置：

```properties
level-type=terravista:perfect_world
```

八套 `terravista:full_*` 以及早期的 `terravista:standard`、`terravista:grand` 注册 ID 和原有生成逻辑仍保留，只供旧存档、旧 JSON 和显式指定这些 ID 的服务器兼容，不再作为新建世界菜单入口。不要修改现有存档的生成器来强行转换世界。安装模组不会自动修改普通世界、下界或末地。

**体验新版请新建“完美世界”存档；要探索要塞或试炼大厅，请开启生成结构。** 旧内置完美世界存档保存的是 `terravista:perfect_world` 注册表引用，不是整份旧设置快照；升级后继续生成新区块会采用新内置定义，可能与旧区块产生接缝。已生成的岛屿、林地、湖岸、洞穴与建筑不会翻新，也不会把已有存档改成群岛。旧完整 JSON 缺少 `world.properties.islandLandformVersion` 时保留旧岛形；`caves.entranceVersion` 低于 4 时不补主岛洞口，低于 5 时不生成深层大洞、洞壁矿脉与浅层刷怪限流。不要从已使用新方块的存档中直接卸载模组。

**湖岸修复：** 旧生成器可能按过粗的溢流高程蓄水，再把紧邻水面的干地硬补到同高；当地形滤波后真正的地面更低，就会留下草顶悬墙和悬空水。新版用更细的地形找出湖盆能留住水的最低出口，仅在相连的洼地内、从真实湖底起填水，不再垒一圈墙。此行为在完整设置中记为 `rivers.lakes.shorelineVersion=1`。[问题湖的同种子对照与孤岛实景](artifacts/island-shores/index.html)。

## 贯通山洞、试炼主厅与末地要塞（alpha.14）

在坡脚的碎石和露岩后面，狭道会转入较宽的洞室；大洞可有侧柱、岩肩和起伏的顶壁。第二处坡面满足水位、屋顶厚度和坡度条件时，两条洞廊在山腹会合，可以从另一个洞口走回地面；找不到安全出口时保留单口洞。不是每个矿口都通往废弃矿井，也不保证有矿或战利品。

- **找要塞：** 正常投掷末影之眼。远处仍指向原版定位选出的要塞；接近一座已加载的重建要塞后，地表投出的眼睛会先指向入口坡道，靠近后指向门楼拱口，不再让人对着庭院背后的草地直挖。沿楼梯盘降到地下庭院，穿过侧面的錾制石砖拱门就是传送门厅；另一条路可下到原有书库、走廊等地下遗构。仍需为未填的原版传送门框架补眼。
- **找试炼大厅：** 仍用制图师的试炼探险家地图。地表入口没有钥匙或宝箱；下到凝灰岩和铜灯的挑高主厅后，从两侧进入战斗翼。将这座建筑原本抽到的试炼刷怪笼和宝库移到侧翼，而不是复制一份；普通与不祥挑战、钥匙、奖励表以及剩余的原版下层房间都保留。

建筑只接管**已经通过原版放置判定**的两个结构，不替换眼睛、地图或全局刷怪规则，不增加要塞环或试炼大厅的频率。若现场净高、接坡或地下连接不安全，则保留该处原版结构。新版兼容标记为 `caves.entranceVersion=3`、`structures.architectureVersion=1`；旧完整 JSON 没有建筑标记时按 0 处理。

建筑和洞廊的设计参考 [Caves & Canyons](https://www.curseforge.com/minecraft/mc-mods/caves-canyons)，没有移植它的代码、地图或材质。[26.3 实机图集与验证边界](artifacts/underground-halls/index.html)。

## 坡脚找洞，按原来的节奏求生（alpha.13）

在坡脚找碎石和同一走向的露岩，沿岩层找背阴的开口。原位置不可用时，一个候选单元最多再试四处坡脚；最多保留一处，仍检查防洪和沿程覆岩。补选的浅洞较短、洞室较小，不生成废矿遗迹、额外矿石或奖励箱。地表矿石仍可能自然露头，线索不预告矿种。附近没有天然坡脚时不硬挖一条深沟。

远离水面的陡坡可以显露更多原有的细地形，河床、湖盆及近岸保留原来的水位约束。内弯缓滩偏细沉积，受冲刷的外弯偏砾石或当地基岩；湿岸靠局部坡度而非海拔区分。林缘和干地出现成片的矮灌丛、蕨类或干草；保留乔木群、原生动物与可采植物，不靠全局增减刷怪或矿石倍率平衡难度。

石灰岩和风化石灰岩仍需镐采集，现在也能当作石质工具和熔炉材料，不必在石灰岩山脚另找圆石才能开局。若大陆中心的初选区块落在深水中，首次建世界会在周边搜索有干燥落脚面的地方；不挪动旧玩家、床、结构或手动指定的出生点。

`caves.entranceVersion=2`、`climate.ecotoneVersion=2` 是生成兼容标记，不是新模式。完整旧预设保留其版本 0/1 的选择；石材物品标签是注册级的配方兼容，不限于新世界。实景、同坐标的资源对照见 [alpha.13 图集](artifacts/survival-trails/index.html)。自动生存盲走 4 次有 1 次在十分钟内进洞，未达到预设的 6/8 目标；洞口候选变近不等于能在地面认出来。

## 区域景观与林地镶嵌（alpha.12）

修正“整片地区只有森林或恶地，群系数量多但风景仍单一”的问题。目标是同一片山水里有河谷草地、林坡、疏林、高地草甸和局部露岩，不是每隔几十格随机换一种气候，也不是新增“阿尔卑斯模式”“湘西模式”或固定景点地图。

- 保留原有地形骨架与山体尺度；温度、湿度的区域跨度适度收紧，地表群系参照尺度从 320 调至 224，不再依靠巨大气候区维持连贯性。
- 在共享排水地势上，以周围约 192 格的高程样本计算局部起伏及相对坡位；结合温湿度、近水距离和随种子连续变化的林冠场，形成数百格量级的林地、开阔地与坡地组合。不是按区块掷骰子。
- 高度冷却更早、连续地生效；高地不再整片借用一个地形区域中心的温湿度，让谷地、林坡和高处草甸有机会形成层次。仍是游戏气候代理，不是实时气象或真实雪线模型。
- 常见的黑森林、恶地和沙漠不再全部绕过局部生态组合；真正干热、暴露的恶地与干旱沙漠仍可保留，湿润石灰岩谷地不因“有石灰岩”就被整体裸化。蘑菇岛、樱花林、苍白之园等特殊群系继续保留。
- 新增河谷草甸、暖地草甸、雪地林隙三类开阔生态；暖地草甸保留相应温湿度，不把热带林隙刷成寒地草原。当前共 19 类陆地生态、4 类河流和 4 类湖泊，全部随同一个 JAR 交付。

`climate.ecotoneVersion=1` 随完整预设保存，旧完整 JSON 缺少时为 0，继续使用原有生态选择。这是只读生成兼容标记，不是新的世界模式。引用内置完美世界 ID 的旧存档仍有上文所述升级风险。

三种子针对性地形/水系回归继续通过：指定大陆样本区中，约 96.2%～98.5% 的陆地点在 512 格采样距离内有水面，小块陆地占比约 0.15%～1.32%；没有恢复遍地高山或大裂谷。原生 26.3 检查另外验证了真实群系解析、批量与标量一致性、生成区块里的林地/开阔地，以及河湖材质、繁茂/滴水石洞穴和实际洞口通行。

实机 reroll、出生地附近的加载区块统计和远景加载完成状态见 `artifacts\landscape-mosaic\index.html`。不承诺每个出生地都同时拥有雪峰、湖泊和森林，也不声称复刻阿尔卑斯或湘西的真实地理。

## 可发现的洞石与矿口遗迹（alpha.11）

洞口不再只是藏在草皮和树根下的开口：新增贴坡、扎根的不对称低矮露岩，洞前有局部草皮退缩、剥土和坡脚碎石。石材按连续风化斑块分布，不再是撒满杂色方块的规整石壳；少量入口保留带树皮的残柱、未闭合横梁和断轨，而不是完整木门框。借鉴“地面上能认出矿口”的设计目标，没有复制《魔兽争霸 III》模型或材质；它们不是金矿富集或奖励箱的保证。

标记和地下通道共用同一入口位置与坡向。入口有短前室、连续台阶与覆岩通道，不是装饰假门，也不恢复遍地大裂谷。废矿口只是局部遗迹，不声称每一处都连接原版废弃矿井结构。

修正原先将带河流水位数据的干燥河谷整体排除的问题，改为检查实际水体、入口高差和安全近水距离；增加候选机会并保留逐段覆岩检查。只在洞口局部约束地表装饰，避免树木、巨型蘑菇堵门，深层矿物和洞穴生成仍保留。

洞石按原生生成区块分别写入，不跨范围读写邻块地形。入口在积雪等地表处理之后收尾，外露过渡使用土砾，下面保留承重岩层；不把普通蘑菇误判成建筑而跳过整段入口。原生测试核对了自然露岩与废矿口的实际通行碰撞、干燥状态、台阶、周边风化地表、凸出地表的岩石及支架/铁轨；外露步道允许可行走薄雪和不阻挡通行的植物。这是生成时的局部地貌近似，不是动态侵蚀或结构受力模拟。

`caves.entranceVersion=1` 随完整预设保存；旧完整 JSON 缺少标记时为 0，保留旧入口逻辑。这是生成兼容标记，不是新的世界模式。密度检查不能保证任意出生点几百格内一定有入口，仍需结合地势探索。实机图和验证边界见 `artifacts\cave-mouths\index.html`。

## 河段自然化（alpha.10）

修正 alpha.9 河流过于类似人工水渠的问题，而不是只将中心线画弯或给宽度添加随机噪声：

- 将实际基础气候的湿度转换为有效径流，并考虑共享地质场的渗透差异；沿原有汇水拓扑累加。其他支流的流量只在汇流处加入，不提前摊到这条支流上游。
- 河宽、河深随汇水强度连续增长，不再到“主河”阈值就封顶；支流/主河宽深参数是水力几何参照值，不承诺每一段具有同样宽度。初生支流允许明显更窄。
- 坡降和实际谷地约束改变宽深比例；弯道形成相对宽深的潭段，主槽偏向外弯，内侧形成较浅的点坝/浅滩，两岸坡形不再使用同一固定模板。
- 保存到区块的水流根据流量代理、过水截面及横向位置计算：近岸较缓，主槽不同，坡降和收束会影响速度。仍沿用兼容的区块附件，不更换网络数据格式。

种子 18421 的定向侵蚀前抽样排除湖泊横断面后，87 个实际湿河道横断面的 P10/P90 约为 **6/42 格**，编码水流覆盖 **1～6 档**。这是指定区域、按实际河流方向测量的横断面，不是全种子或每个河段的保证。三种子水面可达性与陆地连通回归继续通过；新模型仍保留真正溢流湖盆和开阔生存地貌。

`rivers.morphologyVersion=1` 随完整预设保存；旧完整 JSON 缺少该字段时为 0，继续使用旧河段模型。它是兼容标记，不是新的世界模式。这里的径流是降雨/集水面积代理，流速是面向游戏交互的近似，**不是实时降雨、三维水量守恒或完整流体模拟**。

原生河段截图和检查记录见 `artifacts\natural-rivers\index.html`；旧生态版图集保留在 `artifacts\natural-world`，不能代替本轮河流形态验收。

## 单模组自然世界整合（alpha.9）

交付形态是一个 Terra Vista JAR，保留 Fabric API 依赖，不捆绑十个外部生成器，也不增加十套世界模式。当前版本新增的是统一自然世界能力，**不是这十个模组全部内容的完整复刻**：

- **16 类陆地生态**：繁花草甸、混交林地、白桦高地、松林山麓、雾润针叶林、河漫滩林地、芦岸湿地、高地草甸、岩质高地、石灰岩丘陵、旱生灌木原、金色稀树草原、热带疏林、季雨林、雪覆松林、滨水荒草甸。
- **4 类气候河流 + 4 类湖泊**：寒地、温带/清水、暖地和热带。选择以真实河湖地形及周围温湿度为依据；海洋保持原生，不用暖色水体覆盖冰冷地区。
- **4 种自然方块**：石灰岩、风化石灰岩、冲积粉土和泥炭土。岩层与繁茂/滴水石洞穴共享碳酸盐岩潜势；冲积层和泥炭随近水距离、湿度和地形匹配，干暖河岸偏沙质，寒地岸边偏砾石。不将泥炭刷到海底。
- **植被与装饰**：复用原版完整树木、花草、苔藓和群系内容，增加生态相关野花、蕨类及岸边甘蔗；保留原生稀有群系。不包含奶酪、家具、食物生产链或其他非自然世界玩法。

原版平原、向日葵平原和积雪平原保持开阔，不因低温/湿度分类就被整体改成森林；沙漠、黑森林以及原有稀有群系也保留。新增生态是补充自然世界，不是清空全部原版环境。该约束覆盖所有种子，已有原生区块回归检查，不能用某个好看的种子替代它。

这是地势 → 水系 → 气候/地质 → 生态群系 → 材质与植被的一条流水线。大尺度、随种子连续变化的生态区域决定群系差异，不按区块掷骰子。现有山脊、河网与湖盆算法不另起一套；浅层覆岩和深层洞穴策略继续生效。

生态群系使用对应原版群系的完整生成定义及原生素材，并继承结构/生态标签；对应的地表材质条件只在本生成器内扩展，不全局替换原版群系或材质规则。新石材加入矿石可替换标签，方块带有独立物品、掉落、创造栏条目、中英文名称及项目自行生成的纹理。

`ecosystemVersion=1` 随完整预设 JSON 保存。旧 JSON 缺少标记时为 0，不自动开启新生态；八套旧 full_* 预设继续保留旧地形和群系选择。内置 ID 引用的升级风险仍按上文处理。

**来源边界**：本层是原创实现，没有搬入 Terralith、WWOO、Streams Reflowing、BOP 或 Meadow 的受限代码/素材，也没有将 Regions Unexplored、Traverse 等完整移植后冒充原创。Climate Rivers 的代码许可与素材许可不同；Terralith 的安装清单和包内许可也有冲突，不能只看清单中的 MIT 标签。后续选择性引入其他项目时必须逐文件核对许可。本轮未改动“林与风1.2”原实例。

本版内容、原生截图、许可核查和明确的覆盖边界见 `artifacts\natural-world\index.html`。alpha.8 的旧图仍保留在 `artifacts\coupled-world`，不能作为新增群系和自然方块的验收图。

## 完美世界的设计取向

借鉴 [Larion](https://modrinth.com/mod/larion-worldgen) 对长河谷、连贯地貌和气候组织的重视，而非其梦幻巨景和扩高世界；借鉴 [WWOO](https://modrinth.com/mod/wwoo) 对熟悉自然环境及群系过渡的重视，而非增加模式或追求极端海拔。这里只参考公开的设计描述，没有引入二者的代码、数据包、方块配置或素材，也没有将它们捆绑为依赖。

当前基线使用改良多大陆，不使用抬升大陆的大陆级阶梯高程；保留原版高度空间和地下生存内容。降低区域陡峭地貌权重与局部起伏，扩大平缓地貌的横向尺度；独立山脉带另有持久化的稀疏度控制，避免“山地权重调低了，山脉仍然铺满世界”。alpha.8 对极端高峰使用连续软压缩，为树林和天空保留高度，而非在上限处削出平台。耦合模型需要海面以上至少 48 格空间。

目标不是普遍压低高度，而是让可居住岸边、森林山麓和远处山形共同组成景观。alpha.6 的实机结果虽然通过数值检查，但存在空缓坡过多、森林树冠单薄的问题，不能视为观感达标。alpha.7 恢复适量坡地与山形，收窄河谷过宽的平整带，单独舒展湖面；本模式保留完整的原生森林群落，不再用旧模板配置替换原生树林。旧预设的模板装饰不变。

早期扩大温湿度分布尺度并减小群系边界扰动，作为连贯景观的起点；alpha.12 将大区气候与局部景观组合分开，避免连贯性变成单一群系铺满视野。alpha.8 起，同一份地势同时决定分水岭、汇水路径、河床高程和溢流湖盆。它仍是有限分辨率的程序化地形与排水模型，**不是完整的地质、水动力或地貌演化模拟**，也不保证每条河都适合全程通航。

### 山水尺度与自然地表

不以无限放大地形为目标：大陆参数由初版的 3000 收至 2000，地形分区由 1400 收至 1100，全局水平缩放由 1.35 收至 1.1；海上群岛密度和覆盖范围也降低，避免靠大量碎岛增加岸线。

alpha.8 从基础地势建立大陆排水网格，以优先洪泛寻找最低溢流口，沿八邻域汇流并累计集水量。集水量决定支流和主河道的尺度，河谷随切深展宽；河水沿下游不抬升，不再统一压到海平面。河道在共享边中点之间圆滑衔接，保留汇流点和接头水位，避免直接把八方向格点折线暴露成直角河。默认 14 的河流参数现在控制河网密度预算，不承诺恰好 14 条独立河道。地表与水路使用同一份水平扭曲，避免各自偏移。

湖泊来自真实高程洼地：符合面积、位置和概率条件的盆地保留溢流高程，其余洼地通过最低溢流路径排水。它们不再仅仅是河道扩宽，也不使用固定种子或手工摆放的湖山地图。排水网格默认约 64 格；大陆较大时自适应降低分辨率，局部细节和海岸掩码另行保留。版本标记 `landscapeVersion=1` 随完整预设 JSON 保存；旧 JSON 缺少标记时继续使用旧引擎。这不等于冻结引用内置 ID 的旧完美世界，升级边界见上文。

从 alpha.6 起默认去掉原版随机地表岩浆池；地下岩浆湖、岩浆泉和岩浆含水层不受这项策略影响。策略只作用于相应生成器的装饰列表，不修改共享原版群系，也不追溯删除已生成方块。实机看到地表岩浆后修复此项，因此早先截图不能充当修复后验收。

alpha.8 三种子（0、18421、9251）的侵蚀前数值抽样中，约 91.2%～95.4% 的干地样本不超过 Y=128，两条坐标轴正向 4 格内起伏均不超过 2 格的占 92.0%～93.4%，最高样本约 Y=241～253。这不是实际全部地形的最高点；干地判断现在使用各列真实水位，包含高处湖泊，不再只看海平面。

水系检查另外以各大陆中心为中心，采样 8192×8192 格、间隔 16 格，并只统计中间 6144×6144 格以留出边缘余量：99.8%～100% 的陆地点在 512 格网格曼哈顿距离内有采样水面；三个样本区中没有距离采样水面超过 1024 格的陆地点。16 格网格上，小于 512×512 格面积的陆地连通分量占陆地采样的 0.05%～1.32%。这是保守的采样距离和粗粒度连通性检查，**不是实际步行路线、精确海岸线面积或全种子保证**。

alpha.8 数值回归、旧预设原始/侵蚀后参照和正式包边界检查通过。26.3 原生服务器验证了新密度函数的标量/批量一致性、普通岩层顶盖、实际区块中的繁茂/滴水石洞穴，以及真实区块生成、地下空腔和重载指纹。本轮实机图、后台 API 回执及验证边界见 `artifacts\coupled-world\index.html`。此前的构图报告 `artifacts\perfect-world-composition` 属于 alpha.7，`artifacts\perfect-world-water` 属于 alpha.6，均不可混作 alpha.8 验收。

### 地表与溶洞的匹配

碳酸盐岩潜势场、距水系距离、地表温湿度和覆岩厚度共同决定地下生态：温湿且富水的适宜区域对应繁茂洞穴，较干的适宜岩区对应滴水石洞穴；火山地形下保留硫磺洞穴，深暗之域仍限于深部。潜势场是程序化地质代理，不是对实际石灰岩方块、水位流动或岩溶化学的模拟。

普通地表下保留约 16～28 格的自适应岩层顶盖，深层噪声洞穴仍在；山坡上按坡向生成局部洞口、缓降通道和有覆岩的洞室，逐段检查通道不能意外切穿另一段地表。完美世界默认关闭另行执行的原版随机洞穴/裂谷雕刻器，避免它们再切开顶盖；不是把全部地下空间填实。完整 JSON 仍可重新启用原版雕刻器，这可能重新产生地表开口。

## 地形与原版内容

完整引擎包含 **12 种基础地形算法**：草原、平原、谷地、两类丘陵、托里登式丘陵、台地、恶地、三类山地和火山，以及独立山脉带、群岛、海岸、大陆架、海底起伏和水系。

旧预设的高程河流、河岸封闭、河道扩宽湖面和跌水沿用原始水文逻辑；完美世界改用上述耦合排水与盆地模型。自然侵蚀、沉积、分层岩石与积雪接入原生生成流程。101 个原始树木/蘑菇模板仍供旧预设或显式开启自定义植被的设置使用；完美世界默认保留原生植被。水流方向和开关通过区块附件保存，供舟船、水流粒子和瀑布交互使用。

保留原版主世界群系集及其内容，包括 `dappled_forest`、`sulfur_caves`、`pale_garden`、`cherry_grove` 和 `deep_dark`。扩展高度的矿石、地下群系分带及结构参数只作用于相应生成器，不修改全局原版群系对象。

旧雕刻器分布、山脉/火山群系使用率、仅矿石兼容石材，以及火山的三个通用缩放参数没有对应的生成实现。耦合模式也不使用旧随机河口分布、湿地参数、旧湖岸高度和地下垂直分带参数。alpha.23 的自定义界面不再列出这些底层字段；完整 JSON 仍保留原有字段和火山权重等有效设置。

## alpha.3 兼容性与出生体验

结构模板的方块分类与拼图缓存现在共用每个模板 Palette 自己的锁，修复并行生成村庄时的 `ConcurrentModificationException`；不同 Palette 仍可并行，不把整个世界生成串行化。

世界类型使用简短名称，正式模组名仍是 **Terra Vista**。参数编辑器补齐了中英文枚举、默认文件名和常用提示；预设 ID、JSON 枚举编码和存档格式不变。

新世界初始化的默认大陆出生点排序新增干地、适中海拔和缓坡偏好，并以指定大陆中心计算距离。只用原始采样，不为选出生点生成侵蚀瓦片；地形数学及结构生成使用的原点不变，世界原点/手动坐标选项保留原行为，不迁移已有存档的出生点。

配套 World Reroll 以 **Rodel.MinecraftLauncher 仓库的 `mods\world-reroll`** 为准，继续使用启动器统一版本 `0.0.1`；本轮修复包含分步村庄定位、可取消加载和近景就绪门槛，并保留该版本的雪地处理与失败重试。它不包含在 Terra Vista JAR 中，也不会被自动替换。独立仓库的 `0.2.1` 包已不再作为本次交付；原型对照与当前验证边界见 `artifacts\full-port-report\village-loading.html`。

## 生成性能

优化不通过减少侵蚀迭代、压低地形高度或替换为原版远景来获得速度：

- 同一瓦片的并发需求共享一次生成；完成结果由生产者发布，避免等待线程重入缓存。
- 每个生成上下文最多保留 **64 个侵蚀后瓦片**，覆盖近景工作集和相邻 LOD 请求。
- 最多保留 **4096 个原始区块采样网格**，复用相邻侵蚀瓦片的重叠边缘；每个瓦片仍使用独立的可变滤波缓冲。
- 原始气候查询有独立的 4096 项缓存及线程局部最近点缓存；缓存命中避免重复创建计算闭包和等待链。
- 地形工作池最多使用 4 个工作线程。缓存上限不是整个 Minecraft 进程的内存上限，高世界和远景仍需要足够内存。
- 水流附件在完整的 256 列处理后只发布一次，临时 LOD 区块不能冒充同坐标的已加载服务器区块进行同步。

2026-11-05 的有界无界面对照使用种子 0、528 高度/-256 最低 Y、自定义高程河川、结构开启、2 个逻辑处理器，并生成 **81 个 FULL 状态区块**：

| 指标 | 保留的原实现 | 优化实现 |
|---|---:|---:|
| 实际耗时 | 56.24 秒 | 45.47 秒 |
| 进程累计 CPU 时间 | 111.34 秒 | 55.63 秒 |
| 瓦片计算任务 | 112 | 27 |
| 重复瓦片任务 | 85 | 0 |

这是特定工作集的一组对照，不是任意机器上的固定倍率，也不是 GPU 帧率测试。两次整机平均 CPU 负载分别约 40.4% 和 35.6%；保真与测量边界见 `artifacts\full-port-report\generation-performance.html`。

## 光影、LOD 与移植阶段验收边界（旧记录）

本节保留此前移植阶段的记录，不代表本轮 alpha.7 构图检查已完成所有历史验收项目；本轮无光影原生截图和后台验证说明以 `artifacts\perfect-world-composition` 为准。

独立实例中已验证以下组件能启动并进入自定义存档：Distant Horizons 3.3.4、Sodium 0.9.2、Iris 1.11.7、Lithium 0.26.3、FerriteCore 9.0.0、Photon 1.4（对应的 26.3/Fabric 发布）。这些组件**不包含在 Terra Vista JAR 中**。

已观察到 Photon Ultra 的真实渲染管线和原生 3840×2160 地面截图；没有启用时间超分辨率。摄影应使用山脚、河岸和谷地视点，而不是云层上方的俯拍。

建议先锁定 60 FPS，再按需要启用远景生成，避免同时进行不锁帧光影渲染和大量后台预生成。当前验证实例已暂停自动 LOD 生成并移除临时自动操作助手；已有 LOD 缓存仍可渲染。

**尚未完成**：完整地面 4K 地形图集、最终 HTML 总报告、正式帧时间/1%低帧对照，以及优化版在完整光影/LOD 组合中的再次客户端验收。原版结构流程得以保留，不代表每类结构的落点都已逐一验收。第三方群系和改写生成器的模组需要分别验证。

## 构建与验证

From the monorepo root, use JDK 25 and the root Gradle wrapper. The 26.3 target also requires Git on `PATH` but works with a shallow checkout.

```powershell
.\gradlew.bat --no-daemon :terravista:verifyModJar :terravista:mc263:verifyModJar
```

Use `--offline` once dependencies are cached. Run the server checks separately for each target:

```powershell
.\gradlew.bat --no-daemon :terravista:mc263:check
.\gradlew.bat --no-daemon :terravista:check
```

`upstreamTest` 包含八个旧预设×两种子的原始/侵蚀后数值参照、12 种独立地形算法，以及缓存复用与隔离检查；`PerfectWorldTest` 检查新模式的生存地貌分布、独立山脉带控制和设置往返兼容，`WaterLandscapeTest` 检查水面距离、河湖存在和陆地连通性。服务器测试默认在 `build\run\fullPortGameTest` 中执行，可通过 `-PgameTestFilter=<确切测试ID>` 限定目标，用 `-PgameTestRunDir=<新目录>` 在生成规则有意变化时验证全新世界，不复用旧区块。

For island changes, run the numerical/codec checks and the native island class in fresh directories. Repeat the native command with seeds `4`, `9251`, and `18421` to cover dune, shield and cliff coasts alongside the reported folded-ridge seed:

```powershell
.\gradlew.bat --offline assemble verifyModJar test upstreamTest --tests '*Island*' acceptanceClientJar
.\gradlew.bat --offline runGameTest -PtestWorldSeed=-6879726259017187849 '-PgameTestRunDir=build\run\scenic-island-review-fresh' '-PgameTestFilter=terravista_test:island_game_tests_*'
```

Always include the namespace in wildcard test selectors: an unqualified pattern targets `minecraft`, not every namespace. Fabric also converts consecutive uppercase letters differently from ordinary camel-case boundaries; prefer the verified class selector over guessing acronym-bearing method IDs. A successful density/preview test does not prove walkability after aquifers and decoration. Retain the native hollow walk and harvestable-tree/boat checks: alpha.23's seed `9251` exposed late sulfur pools and spikes that blocked a numerically open gallery. The fix shares the existing narrow walk-footprint guard, with regression checks for the exact obstruction and unaffected deep/remote positions.

For village siting, run the paired native check below in **two fresh directories**. The test-only large-island dimension derives its preset and noise graph from the shipped island resources, not a separate hand-authored terrain fixture.

```powershell
.\gradlew.bat --offline runGameTest -PtestWorldSeed=60 -PtestStructures '-PgameTestRunDir=build\run\island-village-on' '-PgameTestFilter=terravista_test:island_game_tests_low_island_can_host*'
.\gradlew.bat --offline runGameTest -PtestWorldSeed=60 '-PgameTestRunDir=build\run\island-village-off' '-PgameTestFilter=terravista_test:island_game_tests_low_island_can_host*'
```

本轮相关服务器检查可分别运行；第一个命令再次运行会核对重载指纹：

```powershell
.\gradlew.bat --offline --no-daemon runGameTest -PgameTestFilter=terravista_test:terrain_game_tests_perfect_world_chunks_and_disk_reload
.\gradlew.bat --offline --no-daemon runGameTest -PgameTestFilter=terravista_test:terrain_game_tests_full_preset_samplers_and_scoped_features
.\gradlew.bat --offline --no-daemon runGameTest -PgameTestFilter=terravista_test:terrain_game_tests_perfect_world_surface_lava_policy
.\gradlew.bat --offline --no-daemon runGameTest -PgameTestFilter=terravista_test:terrain_game_tests_perfect_world_keeps_native_forest_features
```

### 不抢焦点的客户端检查

`src\acceptanceClient` 是独立、默认关闭的测试附件，不包含在正式 JAR 或源码发布包中：

```powershell
.\gradlew.bat --offline --no-daemon acceptanceClientJar verifyModJar
```

仅给独立测试实例安装 `build\acceptance` 中的附件，并在该次启动传入 `TERRAVISTA_ACCEPTANCE=1`。随后可通过现有游戏桥的 `command.execute` 调用游戏内命令：

```text
terravista_acceptance status
terravista_acceptance survey
terravista_acceptance capture lake-shore
terravista_acceptance create 9251
```

`survey` 只检查玩家周围已加载区块，记录实际岩层顶盖、地下空气、洞口和可进入的洞室，不加载远处区块，不修改地形。

截图直接读取原生帧缓冲，不读取桌面，不激活窗口，不发送桌面键鼠事件。创建世界走原生 `WorldOpenFlows`，只新增带唯一名称的完美世界测试存档，不删除旧世界。命令仅接受具有原生相应权限的本机单人世界玩家，联机发布后不可用。截图及状态分别保存到该实例的 `screenshots` 和 `terravista-acceptance-status.json`；必须核对任务真正 `completed`、本地区块已经加载、DH 生成队列归零，不能把“截图文件生成了”误作“地形已经加载完”。

如需从标题界面直接启动一个新测试世界，可同时设置 `TERRAVISTA_ACCEPTANCE_CREATE_SEED`。重开本附件创建的实验性存档时，显式设置匹配的 `TERRAVISTA_ACCEPTANCE_OPEN_WORLD`，附件只会对这类测试存档的实验性提示调用原生“备份后加载”流程，不处理降级等其它提示。正式游玩不要启用这些测试环境变量。

`benchmarkTerrain` 仅测试早期 `standard`/`grand` 的轻量内核，不应当作为完整移植版区块吞吐量的证据。

算法来源与修改边界见 `NOTICE`；许可证见 `LICENSE`。升级 alpha 版本前请备份存档，尚未生成区域的错误修正可能影响其生成结果。
