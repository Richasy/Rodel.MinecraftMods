import Link from "next/link";
import { ChevronRight, ArrowLeft, ArrowRight, Clock3 } from "lucide-react";
import { notFound } from "next/navigation";
import { source } from "@/lib/source";
import { sourceEn } from "@/lib/source-en";
import { getAllPages, localized, type Locale } from "@/lib/navigation";
import { issuesUrl, modVersion } from "@/lib/site-metadata";
import { Contents, CopyLink } from "@/components/site-shell";
import { getMDXComponents } from "@/components/mdx";

export async function DocumentationPage({
  slug,
  locale,
}: {
  slug?: string[];
  locale: Locale;
}) {
  const en = locale === "en",
    pages = getAllPages(locale);
  const page = (en ? sourceEn : source).getPage(slug);
  if (!page) notFound();
  const MDX = page.data.body,
    index = pages.findIndex((item) => item.url === page.url);
  const entry = pages[index],
    previous = pages[index - 1],
    next = pages[index + 1];
  const text = await page.data.getText("processed");
  const minutes = Math.max(
    2,
    Math.ceil(en ? text.split(/\s+/).length / 210 : text.length / 400),
  );

  return (
    <>
      <main id="main-content" className="doc-main">
        <div className="breadcrumb">
          <Link href={localized("/docs", locale)}>
            {en ? "Play guide" : "玩法教程"}
          </Link>
          <ChevronRight size={12} />
          <span>{entry?.group}</span>
        </div>
        <div className="article-meta">
          <span className="eyebrow">HEARTH &amp; HARVEST / PLAYBOOK</span>
          <span>
            <Clock3 size={13} />
            {en ? `${minutes} min read` : `约 ${minutes} 分钟`}
          </span>
        </div>
        <h1>{page.data.title}</h1>
        <p className="doc-description">{page.data.description}</p>
        <div className="article-tools">
          <span>
            {en
              ? `Minecraft 26.3 · Fabric · Mod v${modVersion}`
              : `Minecraft 26.3 · Fabric · 模组 v${modVersion}`}
          </span>
          <CopyLink locale={locale} />
        </div>
        <article className="prose">
          <MDX components={getMDXComponents()} />
        </article>
        <div className="article-end">
          <span>{en ? "Continue cooking" : "继续翻阅食谱"}</span>
          <span className="tiny-blocks">▪ ▪ ▪</span>
        </div>
        <nav
          className="page-navigation"
          aria-label={en ? "Adjacent guides" : "相邻教程"}
        >
          {previous ? (
            <Link href={previous.url}>
              <small>
                <ArrowLeft size={13} />
                {en ? "Previous" : "上一篇"}
              </small>
              <strong>{previous.title}</strong>
            </Link>
          ) : (
            <div />
          )}
          {next ? (
            <Link href={next.url}>
              <small>
                {en ? "Next" : "下一篇"}
                <ArrowRight size={13} />
              </small>
              <strong>{next.title}</strong>
            </Link>
          ) : (
            <Link href={localized("/docs", locale)}>
              <small>
                {en ? "Back to the guide" : "回到目录"}
                <ArrowRight size={13} />
              </small>
              <strong>
                {en ? "Welcome to Hearth & Harvest" : "欢迎来到炉灶与丰收"}
              </strong>
            </Link>
          )}
        </nav>
        <p className="doc-feedback">
          {en
            ? "Spotted a missing tip or recipe detail? "
            : "发现配方或机制有疑问？ "}
          <a href={issuesUrl} target="_blank" rel="noreferrer">
            {en ? "Open an issue on GitHub ↗" : "前往 GitHub 提交反馈 ↗"}
          </a>
        </p>
      </main>
      <Contents items={page.data.toc} locale={locale} />
    </>
  );
}
