"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { ArrowLeft, ArrowUpRight } from "lucide-react";
import { getNavigation, localized, type Locale } from "@/lib/navigation";
import { issuesUrl } from "@/lib/site-metadata";

export function DocsSidebar({ locale = "zh" }: { locale?: Locale }) {
  const path = usePathname().replace(/\/$/, "");
  const en = locale === "en";

  return (
    <aside className="docs-sidebar">
      <Link href={localized("/", locale)} className="back-home">
        <ArrowLeft size={14} />
        {en ? "Back to home" : "返回首页"}
      </Link>
      <div className="sidebar-heading">
        <span className="eyebrow">HEARTH &amp; HARVEST / GUIDE</span>
        <strong>{en ? "Play guide" : "玩法教程"}</strong>
      </div>
      <nav aria-label={en ? "Documentation" : "教程目录"}>
        {getNavigation(locale).map((group) => (
          <div className="sidebar-group" key={group.title}>
            <h2>
              <span>{group.number}</span>
              {group.title}
            </h2>
            {group.items.map((item) => (
              <Link
                href={item.url}
                key={item.url}
                aria-current={path === item.url ? "page" : undefined}
              >
                {item.title}
              </Link>
            ))}
          </div>
        ))}
      </nav>
      <a
        className="sidebar-feedback"
        href={issuesUrl}
        target="_blank"
        rel="noreferrer"
      >
        {en ? "Report an issue" : "反馈问题或建议"}
        <ArrowUpRight size={14} />
      </a>
    </aside>
  );
}
