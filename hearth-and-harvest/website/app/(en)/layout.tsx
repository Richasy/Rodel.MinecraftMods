import type { Metadata } from "next";
import { siteOrigin } from "@/lib/site-metadata";
import { Header, Footer } from "@/components/site-shell";
import "@/app/global.css";

export const metadata: Metadata = {
  metadataBase: new URL(siteOrigin),
  title: {
    default: "Hearth & Harvest · Minecraft 26.3 Culinary & Farming Playbook",
    template: "%s · Hearth & Harvest Play Guide",
  },
  description:
    "Player guide for Hearth & Harvest on Minecraft 26.3 Fabric: tactile cooking workstations, 5-tier thermal brewing, cheese aging, Copper Kettle tea, Miner's Copper Cups, 3D plating, and Taste Journal progression.",
  robots: { index: true, follow: true },
  icons: { icon: "/assets/icon.png" },
};

export default function Layout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" suppressHydrationWarning data-scroll-behavior="smooth">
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
          Skip to content
        </a>
        <Header />
        {children}
        <Footer />
      </body>
    </html>
  );
}
