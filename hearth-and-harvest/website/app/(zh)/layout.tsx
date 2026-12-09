import type { Metadata } from "next";
import { siteOrigin } from "@/lib/site-metadata";
import { Header, Footer } from "@/components/site-shell";
import "@/app/global.css";

export const metadata: Metadata = {
  metadataBase: new URL(siteOrigin),
  title: {
    default: "炉灶与丰收 · Minecraft 26.3 烹饪与农耕玩法指南",
    template: "%s · 炉灶与丰收玩法教程",
  },
  description:
    "《炉灶与丰收》（Hearth & Harvest）Minecraft 26.3 Fabric 模组完整玩法教学：手感厨房、五档温层、酿造奶酪、红铜茶壶、矿工铜杯、3D 摆盘、《味蕾手账》与三界食材生态。",
  robots: { index: true, follow: true },
  icons: { icon: "/assets/icon.png" },
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="zh-CN" suppressHydrationWarning data-scroll-behavior="smooth">
      <head>
        <script
          dangerouslySetInnerHTML={{
            __html:
              "try{document.documentElement.dataset.theme=localStorage.getItem('hearthharvest-docs-theme')||'light'}catch{}",
          }}
        />
      </head>
      <body>
        <a className="skip-link" href="#main-content">
          跳到正文
        </a>
        <Header />
        {children}
        <Footer />
      </body>
    </html>
  );
}
