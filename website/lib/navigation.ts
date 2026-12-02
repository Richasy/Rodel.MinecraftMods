export const navigation = [
  {
    title: "开荒入门",
    number: "01",
    items: [
      { title: "欢迎来到炉灶与丰收", url: "/docs" },
      { title: "安装与运行环境", url: "/docs/start/install" },
      { title: "第一天：刀耕火种与建灶", url: "/docs/start/first-kitchen" },
    ],
  },
  {
    title: "厨房与烹饪",
    number: "02",
    items: [
      { title: "炉灶、厨锅、煎锅与砧板", url: "/docs/kitchen/workstations" },
      { title: "五档温层与槽位锁定", url: "/docs/kitchen/thermal-and-locking" },
      {
        title: "食谱精选与饱腹/舒适增益",
        url: "/docs/kitchen/recipes-and-buffs",
      },
    ],
  },
  {
    title: "酿造、茶饮与餐桌",
    number: "03",
    items: [
      { title: "窖藏酿造与奶酪熟成", url: "/docs/brewing/keg-and-cheese" },
      { title: "茶树采摘与红铜茶壶", url: "/docs/brewing/tea-and-kettle" },
      { title: "矿工铜杯与便携浓汤", url: "/docs/brewing/copper-cup" },
      {
        title: "3D 餐桌摆盘与《味蕾手账》",
        url: "/docs/brewing/plating-and-journal",
      },
    ],
  },
  {
    title: "农耕、生态与探索",
    number: "04",
    items: [
      {
        title: "有机堆肥、沃土与特色作物",
        url: "/docs/world/farming-and-soils",
      },
      {
        title: "野外采集与三界食材生态",
        url: "/docs/world/wild-and-dimensions",
      },
      { title: "主厨村民与探索建筑", url: "/docs/world/structures-and-chef" },
      {
        title: "绳索、安全网与画布告示牌",
        url: "/docs/world/building-and-signs",
      },
    ],
  },
  {
    title: "垂钓、盲盒与私家渔场",
    number: "05",
    items: [
      {
        title: "竹铜钓竿、渔具箱与交互收线",
        url: "/docs/fishing/rods-and-reeling",
      },
      {
        title: "22 种鱼类、实体盲盒与《垂钓手记》",
        url: "/docs/fishing/species-and-blindbox",
      },
      {
        title: "私家生态鱼塘、水族馆与海鲜飨宴",
        url: "/docs/fishing/ponds-and-aquarium",
      },
    ],
  },
  {
    title: "进阶、配置与帮助",
    number: "06",
    items: [
      { title: "40 项生存进度全攻略", url: "/docs/reference/advancements" },
      { title: "配置文件与调优指南", url: "/docs/reference/configuration" },
      { title: "常见问题与排查", url: "/docs/reference/faq" },
      { title: "关于《炉灶与丰收》", url: "/docs/reference/about" },
    ],
  },
];

export type Locale = "zh" | "en";

export function localized(url: string, locale: Locale) {
  return locale === "en" && url.startsWith("/")
    ? "/en" + (url === "/" ? "" : url)
    : url;
}

const english: Record<string, string> = {
  开荒入门: "Getting started",
  厨房与烹饪: "Kitchen & cooking",
  "酿造、茶饮与餐桌": "Brewing, tea & dining",
  "农耕、生态与探索": "Farming, ecology & world",
  "垂钓、盲盒与私家渔场": "Fishing, blind-boxes & fishery",
  "进阶、配置与帮助": "Reference & help",
  欢迎来到炉灶与丰收: "Welcome to Hearth & Harvest",
  安装与运行环境: "Installation & setup",
  "第一天：刀耕火种与建灶": "Day one: knives & your first kitchen",
  "炉灶、厨锅、煎锅与砧板": "Stove, pot, skillet & board",
  五档温层与槽位锁定: "5-tier thermal & slot locking",
  "食谱精选与饱腹/舒适增益": "Signature dishes & food buffs",
  窖藏酿造与奶酪熟成: "Fermentation keg & cheese aging",
  茶树采摘与红铜茶壶: "Tea bushes & copper kettle",
  矿工铜杯与便携浓汤: "Miner's copper cup",
  "3D 餐桌摆盘与《味蕾手账》": "3D table plating & Taste Journal",
  "有机堆肥、沃土与特色作物": "Compost, rich soil & crops",
  野外采集与三界食材生态: "Wild flora & tri-dimensional cuisine",
  主厨村民与探索建筑: "Chef villager & exploration structures",
  "绳索、安全网与画布告示牌": "Ropes, safety nets & canvas signs",
  "竹铜钓竿、渔具箱与交互收线": "Bamboo-Copper Rod, Tackle Box & reeling",
  "22 种鱼类、实体盲盒与《垂钓手记》":
    "22 fish species, blind-boxes & Angler's Journal",
  "私家生态鱼塘、水族馆与海鲜飨宴": "Ecology ponds, aquariums & seafood",
  "40 项生存进度全攻略": "All 40 survival advancements",
  配置文件与调优指南: "Configuration & tuning",
  常见问题与排查: "FAQ & troubleshooting",
  "关于《炉灶与丰收》": "About Hearth & Harvest",
};

export function getNavigation(locale: Locale) {
  return navigation.map((group) => ({
    ...group,
    title: locale === "en" ? english[group.title] : group.title,
    items: group.items.map((item) => ({
      ...item,
      title: locale === "en" ? english[item.title] : item.title,
      url: localized(item.url, locale),
    })),
  }));
}

export function getAllPages(locale: Locale) {
  return getNavigation(locale).flatMap((group) =>
    group.items.map((item) => ({ ...item, group: group.title })),
  );
}
