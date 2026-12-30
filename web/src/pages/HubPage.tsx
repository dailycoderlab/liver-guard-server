import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  ChevronLeft,
  ChevronRight,
  Download,
  Layers,
  RefreshCw,
  Search,
  Target,
  X,
} from 'lucide-react';
import { api, ApiError } from '@/api/client';
import type { HubScriptListResponse } from '@/api/types';

type SortKey = 'updated' | 'downloads' | 'newest';

const SORT_OPTIONS: Array<{ value: SortKey; label: string }> = [
  { value: 'updated', label: '最近更新' },
  { value: 'downloads', label: '最多导入' },
  { value: 'newest', label: '最新发布' },
];

const PAGE_SIZE = 18;

function formatDate(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleDateString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit' });
}

export function HubPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const urlQ = searchParams.get('q') ?? '';
  const urlTag = searchParams.get('tag') ?? '';
  const urlSort = (searchParams.get('sort') as SortKey) || 'updated';
  const urlPage = Math.max(1, Number(searchParams.get('page') || '1') || 1);

  const [inputQ, setInputQ] = useState(urlQ);
  const [data, setData] = useState<HubScriptListResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    document.title = '脚本广场 · LiverGuard';
  }, []);

  useEffect(() => {
    setInputQ(urlQ);
  }, [urlQ]);

  const fetchList = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await api.listHubScripts({
        q: urlQ,
        tag: urlTag,
        sort: urlSort,
        page: urlPage,
        pageSize: PAGE_SIZE,
      });
      setData(res);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '加载脚本广场失败，请稍后重试');
    } finally {
      setLoading(false);
    }
  }, [urlQ, urlTag, urlSort, urlPage]);

  useEffect(() => {
    void fetchList();
  }, [fetchList]);

  const updateParams = (patch: { q?: string; tag?: string; sort?: SortKey; page?: number }) => {
    const next = new URLSearchParams(searchParams);
    const nextQ = patch.q !== undefined ? patch.q : urlQ;
    const nextTag = patch.tag !== undefined ? patch.tag : urlTag;
    const nextSort = patch.sort !== undefined ? patch.sort : urlSort;
    const nextPage = patch.page !== undefined ? patch.page : 1;

    if (nextQ.trim()) next.set('q', nextQ.trim());
    else next.delete('q');
    if (nextTag.trim()) next.set('tag', nextTag.trim());
    else next.delete('tag');
    if (nextSort && nextSort !== 'updated') next.set('sort', nextSort);
    else next.delete('sort');
    if (nextPage > 1) next.set('page', String(nextPage));
    else next.delete('page');

    setSearchParams(next);
  };

  const handleSearch = (e: FormEvent) => {
    e.preventDefault();
    updateParams({ q: inputQ, page: 1 });
  };

  const totalPages = data ? Math.max(1, Math.ceil(data.total / data.pageSize)) : 1;

  return (
    <div className="space-y-7 pt-4">
      <section className="flex flex-col justify-between gap-4 border-b border-[var(--line)] pb-6 sm:flex-row sm:items-end">
        <div>
          <p className="lg-eyebrow mb-2">Script Hub</p>
          <h1 className="m-0 text-[clamp(28px,4vw,38px)] leading-[1.1] font-bold tracking-[-0.025em] text-[var(--ink)]">
            社区脚本广场
          </h1>
          <p className="mt-2 mb-0 text-[15px] text-[var(--ink2)]">
            在线查看完整流程图与模板素材，一键唤起桌面客户端导入使用。
          </p>
        </div>
        {data && (
          <div className="text-left text-[13px] text-[var(--ink3)] sm:text-right">
            共 <strong className="font-semibold text-[var(--ink)]">{data.total}</strong> 个公开脚本
          </div>
        )}
      </section>

      {/* Search + Segmented Sort */}
      <div className="flex flex-col gap-3 md:flex-row md:items-center md:justify-between">
        <form onSubmit={handleSearch} className="flex flex-1 gap-2 md:max-w-md">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[var(--ink3)]" />
            <input
              type="text"
              value={inputQ}
              onChange={(e) => setInputQ(e.target.value)}
              placeholder="搜索脚本名称、简介或作者…"
              className="lg-input w-full pr-8 pl-9"
            />
            {inputQ && (
              <button
                type="button"
                onClick={() => {
                  setInputQ('');
                  if (urlQ) updateParams({ q: '', page: 1 });
                }}
                className="absolute top-1/2 right-2.5 -translate-y-1/2 border-0 bg-transparent p-0 text-[var(--ink3)] hover:text-[var(--ink)]"
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>
          <button type="submit" className="lg-btn shrink-0">
            搜索
          </button>
        </form>

        <div className="flex items-center gap-2">
          <div className="lg-seg" role="tablist" aria-label="排序方式">
            {SORT_OPTIONS.map((opt) => (
              <button
                key={opt.value}
                type="button"
                role="tab"
                aria-selected={urlSort === opt.value}
                onClick={() => updateParams({ sort: opt.value, page: 1 })}
              >
                {opt.label}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={() => void fetchList()}
            disabled={loading}
            title="刷新广场"
            aria-label="刷新广场"
            className="lg-icon-btn h-[38px] w-[38px]"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {/* Tag filter chips */}
      {data && data.tags.length > 0 && (
        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => updateParams({ tag: '', page: 1 })}
            className={`lg-chip ${!urlTag ? 'lg-chip-active' : ''}`}
          >
            全部
          </button>
          {data.tags.map((tag) => {
            const active = urlTag === tag;
            return (
              <button
                key={tag}
                type="button"
                onClick={() => updateParams({ tag: active ? '' : tag, page: 1 })}
                className={`lg-chip ${active ? 'lg-chip-active' : ''}`}
              >
                {tag}
              </button>
            );
          })}
        </div>
      )}

      {error && (
        <div
          className="rounded-xl border px-4 py-3 text-sm"
          style={{ background: 'var(--danger-bg)', borderColor: 'var(--danger-line)', color: 'var(--danger)' }}
        >
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {Array.from({ length: 6 }).map((_, i) => (
            <div
              key={i}
              className="h-44 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]"
            />
          ))}
        </div>
      ) : !data || data.items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[var(--line)] bg-[var(--card)] px-6 py-16 text-center">
          <p className="m-0 text-[15px] font-medium text-[var(--ink)]">
            {urlQ || urlTag ? '没有找到匹配的脚本' : '广场暂时还没有公开脚本'}
          </p>
          <p className="mt-2 mb-0 text-[13.5px] text-[var(--ink3)]">
            {urlQ || urlTag
              ? '试试清空搜索词或切换其他标签。'
              : '在 LiverGuard 桌面端打开脚本后，点击「发布到广场」即可分享给社区。'}
          </p>
        </div>
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {data.items.map((item) => (
              <Link
                key={item.id}
                to={`/hub/${item.id}`}
                className="lg-card lg-card-hover flex flex-col justify-between p-5 text-inherit no-underline"
              >
                <div className="space-y-2.5">
                  <div className="flex items-start justify-between gap-2">
                    <h2 className="m-0 line-clamp-1 text-[16px] font-semibold tracking-[-0.01em] text-[var(--ink)]">
                      {item.title}
                    </h2>
                    <span className="lg-badge shrink-0 font-mono text-[11px]">v{item.version}</span>
                  </div>

                  <p className="m-0 line-clamp-2 min-h-[2.6rem] text-[13.5px] leading-relaxed text-[var(--ink2)]">
                    {item.description?.trim() || '暂无脚本简介'}
                  </p>

                  {item.tags.length > 0 && (
                    <div className="flex flex-wrap gap-1.5 pt-0.5">
                      {item.tags.slice(0, 4).map((tag) => (
                        <span
                          key={tag}
                          className="rounded-md bg-[var(--bg2)] px-2 py-0.5 text-[11.5px] text-[var(--ink2)]"
                        >
                          {tag}
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                <div className="mt-5 flex items-center justify-between border-t border-[var(--line)] pt-3 text-[12px] text-[var(--ink3)]">
                  <div className="flex min-w-0 items-center gap-1.5">
                    {item.authorAvatar ? (
                      <img
                        src={item.authorAvatar}
                        alt={item.authorName}
                        className="h-4 w-4 shrink-0 rounded-full object-cover"
                      />
                    ) : (
                      <span
                        className="flex h-4 w-4 shrink-0 items-center justify-center rounded-full text-[9px] font-semibold"
                        style={{ background: 'var(--bg2)', color: 'var(--ink2)' }}
                      >
                        {(item.authorName || '?').slice(0, 1).toUpperCase()}
                      </span>
                    )}
                    <span className="truncate text-[var(--ink2)]">{item.authorName}</span>
                  </div>

                  <div className="flex shrink-0 items-center gap-2.5">
                    <span className="inline-flex items-center gap-0.5" title="节点数">
                      <Layers className="h-3 w-3" />
                      {item.nodeCount}
                    </span>
                    <span className="inline-flex items-center gap-0.5" title="目标数">
                      <Target className="h-3 w-3" />
                      {item.targetCount}
                    </span>
                    <span className="inline-flex items-center gap-0.5" title="导入次数">
                      <Download className="h-3 w-3" />
                      {item.downloadCount}
                    </span>
                    <span>{formatDate(item.updatedAt)}</span>
                  </div>
                </div>
              </Link>
            ))}
          </div>

          {totalPages > 1 && (
            <div className="flex items-center justify-center gap-3 pt-2">
              <button
                type="button"
                disabled={urlPage <= 1}
                onClick={() => updateParams({ page: urlPage - 1 })}
                className="lg-btn lg-btn-sm lg-btn-ghost"
              >
                <ChevronLeft className="h-4 w-4" />
                上一页
              </button>
              <span className="text-[13px] text-[var(--ink3)]">
                第 {urlPage} / {totalPages} 页
              </span>
              <button
                type="button"
                disabled={urlPage >= totalPages}
                onClick={() => updateParams({ page: urlPage + 1 })}
                className="lg-btn lg-btn-sm lg-btn-ghost"
              >
                下一页
                <ChevronRight className="h-4 w-4" />
              </button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
