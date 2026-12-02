import Link from "next/link";
import {
  ArrowRight,
  ArrowUpRight,
  BookOpen,
  Flame,
  Sparkles,
  UtensilsCrossed,
} from "lucide-react";
import { localized, type Locale } from "@/lib/navigation";
import { versionedAssetUrl } from "@/lib/image-assets.mjs";
import { modVersion, repoUrl } from "@/lib/site-metadata";

const topics = [
  {
    icon: "cooking",
    slug: "kitchen/workstations",
    zh: "炉灶与手感下厨",
    en: "Tactile kitchen craft",
    description:
      "给厨锅翻搅提速、在砧板连刀切配、为煎锅抛锅翻面；再配上下界炉灶极炽火力与槽位锁定自动化。",
    english:
      "Stir simmering pots, multi-chop on the cutting board, flip sizzling skillets, and automate with 5-tier heat and slot locking.",
  },
  {
    icon: "brewing",
    slug: "brewing/keg-and-cheese",
    zh: "窖藏酿造与红铜茶壶",
    en: "Cellar brewing & tea steeping",
    description:
      "按冷暖温层在酿造木桶里发酵 12 款果酒/麦酒与双色奶酪轮；再采摘茶树与果园冲泡 10 种提神解酒热饮。",
    english:
      "Ferment 12 brews, wines, and pickles plus Flaxen/Scarlet cheese by cellar temperature, then steep 10 teas, coffees, and warm soy milk.",
  },
  {
    icon: "journal",
    slug: "brewing/plating-and-journal",
    zh: "3D 摆盘与《味蕾手账》",
    en: "3D plating & Taste Journal",
    description:
      "将碗装、盘装、瓶装与杯装料理直接摆上餐桌享用；用《味蕾手账》记录尝鲜足迹，解锁永久生命上限红心。",
    english:
      "Plate meals onto tables across 5 vessel forms, eat directly off the counter, and unlock permanent max-health hearts in your Taste Journal.",
  },
  {
    icon: "farming",
    slug: "world/farming-and-soils",
    zh: "沃土果园、灌溉与三界食材",
    en: "Orchards, irrigation & rich soil",
    description:
      "用红铜洒水器、收获镰刀、木质棚架、种植箱与稻草人打理 13 种主世界作物和柠檬/蜜桃果园，再远征三界收集珍稀食材。",
    english:
      "Irrigate 9x9 Rich Soil plots with Copper Sprinklers, sweep 3x3 crops with Harvest Scythes, grow Wooden Trellises and Lemon/Peach orchards, and forage all three dimensions.",
  },
  {
    icon: "fishing",
    slug: "fishing/rods-and-reeling",
    zh: "竹铜垂钓与实体盲盒开箱",
    en: "Tactile angling & blind-box rituals",
    description:
      "在渔具箱为竹铜钓竿自由装配 5 钩 4 漂 4 饵，挑战准星张力收线与打窝鱼群，在砧板撬珍珠牡蛎、放置沉船箱触发 24 刻喷泉开箱。",
    english:
      "Customize your Bamboo-Copper Rod at the Tackle Box, master the crosshair reeling gauge across water, lava, and void, shuck Pearl Oysters, and unbox Sunken Crates in-world.",
  },
  {
    icon: "aquarium",
    slug: "fishing/ponds-and-aquarium",
    zh: "私家生态鱼塘与无缝水族馆",
    en: "Private ecology ponds & aquariums",
    description:
      "复用五档温层打造蓝冰冷水塘、下界熔岩塘与水下网箱繁育 22 种鱼类，拼装 45 格发光水族箱、镶金鱼王挂牌与海港海鲜盛宴。",
    english:
      "Build cold, lava, and void Ecology Ponds, farm passive Aquaculture Cages, connect glowing 45-cell Aquarium Tanks, mount gilded Trophy Plaques, and serve the Harbor Seafood Platter.",
  },
];

function getScreens(locale: Locale) {
  return [
    {
      file: "screenshots/v05-harbor-fishery.webp",
      zh: "垂钓者码头、蓝冰/熔岩生态鱼塘与盲盒箱阵",
      en: "Angler's pier, cold & lava Ecology Ponds & blind-box crates",
      slug: "fishing/ponds-and-aquarium",
    },
    {
      file: "screenshots/v05-aquarium-gallery.webp",
      zh: "5×2 无缝发光水族箱、鱼王挂牌与海港海鲜宴",
      en: "5×2 glowing Aquarium Tank, gilded Trophy Plaques & seafood banquet",
      slug: "fishing/ponds-and-aquarium",
    },
    {
      file: "screenshots/v05-fishing-hud.webp",
      zh: "准星张力收线条、打窝鱼群与巨物鱼王横幅",
      en: "Crosshair tension gauge, chum shoal & Trophy reveal banner",
      slug: "fishing/rods-and-reeling",
    },
    {
      file: "screenshots/v05-tackle-box-gui.webp",
      zh: "渔具箱模块化挂钩、浮漂与鱼饵装配",
      en: "Modular Tackle Box hook, bobber & bait loadout",
      slug: "fishing/rods-and-reeling",
    },
    {
      file: "screenshots/v05-pond-core-gui.webp",
      zh: "生态鱼塘核心五档温层仪表盘与鱼籽收获",
      en: "Ecology Pond Core thermal dashboard & roe harvest",
      slug: "fishing/ponds-and-aquarium",
    },
    {
      file: "screenshots/v05-angler-journal-gui.webp",
      zh: "《垂钓手记》22 鱼种四维印章与栖息地线索",
      en: "Angler's Journal 4-stamp encyclopedia & habitat clues",
      slug: "fishing/species-and-blindbox",
    },
    {
      file: "screenshots/phase3-homestead.webp",
      zh: "果园、红铜洒水器与木质棚架农场",
      en: "Orchards, Copper Sprinkler & trellis farm",
      slug: "world/farming-and-soils",
    },
    {
      file: "screenshots/phase3-banquet.webp",
      zh: "丰收果园宴席、麻婆豆腐与果酒茶饮",
      en: "Orchard Harvest Feast, Mapo Tofu & wines",
      slug: "kitchen/recipes-and-buffs",
    },
    {
      file: "screenshots/kitchen-plating.webp",
      zh: "3D 餐桌摆盘与盛宴岛台",
      en: "3D table plating & dining island",
      slug: "brewing/plating-and-journal",
    },
    {
      file: "screenshots/feast-and-signs.webp",
      zh: "主厨酒馆、酿造奶酪与画布告示牌",
      en: "Chef tavern, brews, feasts & signs",
      slug: "world/structures-and-chef",
    },
    {
      file: "screenshots/keg-gui.webp",
      zh: "酿造木桶五档温层与窖藏酿造",
      en: "Fermentation Keg & 5-tier cellar brewing",
      slug: "brewing/keg-and-cheese",
    },
    {
      file:
        locale === "zh"
          ? "screenshots/zh-cooking-pot-gui.webp"
          : "screenshots/en-cooking-pot-gui.webp",
      zh: "厨锅内置食谱书与槽位锁定",
      en: "Cooking Pot Recipe Book & slot locking",
      slug: "kitchen/thermal-and-locking",
    },
  ];
}

export function HomePage({ locale }: { locale: Locale }) {
  const en = locale === "en",
    t = (zh: string, eng: string) => (en ? eng : zh),
    url = (href: string) => localized(href, locale);
  const screens = getScreens(locale);

  return (
    <main id="main-content">
      <section className="home-hero poc-hero">
        <div className="hero-grid" aria-hidden="true" />
        <div className="hero-topline">
          <span>
            <span className="status-dot" /> HEARTH &amp; HARVEST · v{modVersion}
          </span>
          <a href={repoUrl} target="_blank" rel="noreferrer">
            {t(
              "Minecraft 26.3 · Fabric 开源模组",
              "Minecraft 26.3 · Open-source Fabric mod",
            )}
            <ArrowUpRight size={13} />
          </a>
        </div>
        <div className="hero-layout">
          <div className="hero-copy">
            <div className="eyebrow">
              <span className="pixel-plus" /> FARMER&apos;S DELIGHT SPIRIT ·
              26.3 NATIVE
            </div>
            <h1>
              {t("炉灶与丰收", "Hearth & Harvest")}
              <br />
              {t("厨房玩法指南", "Player Playbook")}
              <span className="poc-label">v0.5</span>
            </h1>
            <p>
              {t(
                "承袭农夫乐事的温暖田园精神，专为 Minecraft 26.3 打造的农耕、烹饪、垂钓与私家渔场模组。",
                "A cozy culinary, farming, interactive fishing, and private aquaculture mod crafted ground-up for Minecraft 26.3.",
              )}
              <br />
              {t(
                "从第一把燧石小刀、滚烫厨锅与 3D 餐桌摆盘，一路走向果园酿造、三界垂钓开箱与无缝发光水族馆。",
                "Go from your first flint knife and simmering pot to orchards, cellar brewing, tri-realm fishing & blind-box rituals, and glowing aquariums.",
              )}
            </p>
            <div className="hero-buttons">
              <Link
                className="button primary"
                href={url("/docs/start/first-kitchen")}
              >
                <Flame size={17} />
                {t("从开荒第一天开始", "Start day-one guide")}
                <ArrowRight size={17} />
              </Link>
              <Link className="button secondary" href={url("/docs")}>
                <BookOpen size={17} />
                {t("浏览全部教程", "Browse all guides")}
              </Link>
            </div>
            <div className="hero-notes">
              <span>
                <UtensilsCrossed size={14} />
                {t("199 方块 · 434 物品", "199 blocks · 434 items")}
              </span>
              <span>
                <Sparkles size={14} />
                {t(
                  "534 条配方 · 22 鱼种 · 40 项进度",
                  "534 recipes · 22 fish · 40 advancements",
                )}
              </span>
            </div>
          </div>
          <div className="hero-product">
            <div className="product-caption">
              <span className="small-square" /> IN-GAME KITCHEN SCENE
              <span>MINECRAFT 26.3</span>
            </div>
            <Link
              href={url("/docs/kitchen/workstations")}
              className="product-frame"
              aria-label={t(
                "查看厨房工作台完整指南",
                "Read the kitchen workstations guide",
              )}
            >
              <img
                src={versionedAssetUrl("/assets/screenshots/kitchen-hero.webp")}
                width="1280"
                height="800"
                alt={t(
                  "炉灶与丰收游戏内实景厨房：红砖炉灶、厨锅、煎锅、砧板、橱柜、作物板条箱与榻榻米",
                  "Hearth & Harvest in-game kitchen with Stove, Cooking Pot, Skillet, Cutting Board, Cabinets, Crates and Tatami",
                )}
                fetchPriority="high"
              />
            </Link>
            <div className="product-bottom">
              <span>
                {t(
                  "炉灶 · 厨锅 · 煎锅 · 砧板 · 橱柜与板条箱",
                  "Stove · Cooking Pot · Skillet · Cutting Board · Cabinets",
                )}
              </span>
              <span>
                {t("游戏内实机画面", "Live in-game render")}
                <span className="inline-pixels">▪ ▪ ▪</span>
              </span>
            </div>
          </div>
        </div>
        <div className="hero-foot">
          <span>
            {t(
              "需要 Minecraft 26.3、Fabric Loader 0.19.5+、Fabric API 与 Java 25。",
              "Requires Minecraft 26.3, Fabric Loader 0.19.5+, Fabric API, and Java 25.",
            )}
          </span>
          <a href="#topics" className="scroll-hint">
            {t("看看模组能玩什么", "Explore core systems")}
            <span>↓</span>
          </a>
        </div>
      </section>

      <section className="content-width intro-section">
        <div className="start-note">
          <BookOpen size={22} />
          <div>
            <h2>
              {t(
                "第一次进存档？三步点亮你的暖心厨房",
                "New world? Three steps to light your first hearth",
              )}
            </h2>
            <p>
              {t(
                "先做一把燧石小刀割草拿草秆，再搭砧板与炉灶放上厨锅，最后合一本《味蕾手账》记录每一道新菜解锁永久红心。",
                "Craft a Flint Knife to cut grass for Straw, set up a Cutting Board, Stove and Cooking Pot, then craft a Taste Journal to earn permanent hearts.",
              )}
            </p>
          </div>
          <Link href={url("/docs/start/first-kitchen")}>
            {t("开荒路线图", "Day-one walkthrough")}
            <ArrowRight size={16} />
          </Link>
        </div>
      </section>

      <section className="path-section content-width poc-topics" id="topics">
        <div className="section-heading">
          <div>
            <span className="eyebrow">CORE PLAYSTYLE</span>
            <h2>{t("六大核心玩法体系", "Six core pillars")}</h2>
          </div>
          <Link className="text-link" href={url("/docs")}>
            {t("查看完整目录", "Full guide index")}
            <ArrowRight size={15} />
          </Link>
        </div>
        <div className="topic-grid">
          {topics.map((topic) => (
            <Link
              className="topic-card"
              key={topic.slug}
              href={url("/docs/" + topic.slug)}
            >
              <img
                className="pixel-art"
                src={versionedAssetUrl(`/assets/topics/${topic.icon}.webp`)}
                alt=""
                width="64"
                height="64"
              />
              <div>
                <h3>
                  {en ? topic.en : topic.zh}
                  <ArrowUpRight size={17} />
                </h3>
                <p>{en ? topic.english : topic.description}</p>
              </div>
            </Link>
          ))}
        </div>
      </section>

      <section className="screenshot-section" id="screenshots">
        <div className="content-width">
          <div className="section-heading">
            <div>
              <span className="eyebrow">IN-GAME GALLERY</span>
              <h2>{t("游戏内实景与界面一览", "Inside Hearth & Harvest")}</h2>
            </div>
            <p>
              {t(
                "点击任意画面直达对应系统的实操教程。",
                "Open any screenshot to jump straight to its gameplay guide.",
              )}
            </p>
          </div>
          <div className="screenshot-grid">
            {screens.map((screen) => (
              <Link
                href={url("/docs/" + screen.slug)}
                key={screen.file}
                className="screenshot-card"
              >
                <div className="screenshot-image">
                  <img
                    src={versionedAssetUrl(`/assets/${screen.file}`)}
                    alt={en ? screen.en : screen.zh}
                    width="1280"
                    height="800"
                    loading="lazy"
                  />
                </div>
                <div>
                  <span>{en ? screen.en : screen.zh}</span>
                  <ArrowUpRight size={16} />
                </div>
              </Link>
            ))}
          </div>
        </div>
      </section>

      <section className="content-width direction-section">
        <div>
          <span className="eyebrow">PROGRESSION LOOP</span>
          <h2>
            {t(
              "从第一碗热汤，到三界飨宴",
              "From your first hot soup to a tri-dimensional feast",
            )}
          </h2>
        </div>
        <div>
          <p>
            {t(
              "《炉灶与丰收》把“种地—备料—下厨—品尝—探索”连成一条彼此回馈的生存循环：厨锅里的暖身汤给你「滋养」与「舒适」，矿工铜杯让 32 份浓汤陪你下矿，手账尝鲜带来实打实的永久生命上限。",
              "Hearth & Harvest weaves farming, prep, cooking, dining, and exploration into one rewarding survival loop: hearty meals fuel you with Nourishment and Comfort, Miner's Copper Cups carry 32-stacked soups underground, and the Taste Journal turns culinary curiosity into permanent health.",
            )}
          </p>
          <p>
            {t(
              "到了中后期，你可以搭一间冷暖分区的酿酒奶酪地窖，拿装配熔岩钩与虚空钩的竹铜钓竿征战三界水域，在砧板撬珍珠牡蛎、放置沉船盲盒箱，再用蓝冰与玄武岩建起私家生态鱼塘与发光水族馆。",
              "As your base grows, build a temperature-zoned brewing cellar, customize a Bamboo-Copper Rod for water, lava, and void fishing, unbox Sunken Crates and Pearl Oysters, and curate private Ecology Ponds and glowing Aquariums.",
            )}
          </p>
          <Link
            className="text-link"
            href={url("/docs/reference/advancements")}
          >
            {t(
              "按 40 项生存进度挑战全收集",
              "Follow all 40 survival advancements",
            )}
            <ArrowRight size={15} />
          </Link>
        </div>
      </section>

      <section className="quick-section content-width">
        <div>
          <span className="eyebrow">QUICK REFERENCE</span>
          <h2>{t("下厨常用速查", "Kitchen quick links")}</h2>
        </div>
        <div className="quick-links">
          <Link href={url("/docs/kitchen/thermal-and-locking")}>
            <span>
              {t("五档温层与漏斗自动化", "5-tier thermal & hopper locking")}
            </span>
            <ArrowUpRight size={18} />
          </Link>
          <Link href={url("/docs/brewing/copper-cup")}>
            <span>
              {t("矿工铜杯怎么装汤与倒回", "How Miner's Copper Cups work")}
            </span>
            <ArrowUpRight size={18} />
          </Link>
          <Link href={url("/docs/world/structures-and-chef")}>
            <span>
              {t(
                "主厨/渔夫交易与 4 种探索建筑",
                "Chef & Fisherman trades + 4 structures",
              )}
            </span>
            <ArrowUpRight size={18} />
          </Link>
          <Link href={url("/docs/fishing/rods-and-reeling")}>
            <span>
              {t(
                "竹铜钓竿改装与准星收线技巧",
                "Rod customization & tension reeling",
              )}
            </span>
            <ArrowUpRight size={18} />
          </Link>
          <Link href={url("/docs/fishing/ponds-and-aquarium")}>
            <span>
              {t(
                "私家冷水/熔岩鱼塘与水族馆搭建",
                "Cold & lava ponds + Aquariums",
              )}
            </span>
            <ArrowUpRight size={18} />
          </Link>
          <Link href={url("/docs/reference/configuration")}>
            <span>
              {t("修改配置文件调优数值", "Tuning hearthharvest-common.json")}
            </span>
            <ArrowUpRight size={18} />
          </Link>
        </div>
      </section>
    </main>
  );
}
