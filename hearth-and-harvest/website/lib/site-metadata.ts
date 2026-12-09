import type { Metadata } from "next";
import { localized, type Locale } from "@/lib/navigation";

export const siteOrigin = "https://hearthharvest.richasy.net";
export const repoUrl = "https://github.com/Richasy/HearthAndHarvest";
export const issuesUrl = `${repoUrl}/issues`;
export const releasesUrl = `${repoUrl}/releases`;
export const modVersion = "0.5.0+26.3";

export function pageAlternates(
  pathname: string,
  locale: Locale,
): Metadata["alternates"] {
  const base = pathname.replace(/^\/en(?=\/|$)/, "") || "/";
  const zh = base.replace(/\/$/, "") + "/";
  const en = localized(zh, "en");
  return {
    canonical: locale === "en" ? en : zh,
    languages: { "zh-CN": zh, en, "x-default": zh },
  };
}
