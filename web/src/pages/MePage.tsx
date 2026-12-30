import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Copy,
  ExternalLink,
  Link2,
  LogIn,
  RefreshCw,
  Search,
  Share2,
  Trash2,
} from 'lucide-react';
import { toast } from 'sonner';
import { api, ApiError } from '@/api/client';
import type { HubScriptSummary, MyShareItem } from '@/api/types';
import { useAuth } from '@/context/AuthContext';
import {
  AlertDialog,
  AlertDialogAction,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from '@/components/ui/alert-dialog';
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';

type MeTab = 'shares' | 'hub';
type PendingDelete =
  | { kind: 'share'; code: string; title: string }
  | { kind: 'hub'; id: string; title: string };

function formatDate(iso: string | null): string {
  if (!iso) return '永久有效';
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function MePage() {
  const { user, loading: authLoading, login } = useAuth();

  const [tab, setTab] = useState<MeTab>('shares');
  const [shares, setShares] = useState<MyShareItem[]>([]);
  const [hubScripts, setHubScripts] = useState<HubScriptSummary[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [pendingDelete, setPendingDelete] = useState<PendingDelete | null>(null);
  const [deleting, setDeleting] = useState(false);

  const fetchAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [shareList, hubList] = await Promise.all([
        api.listMyShares(),
        api.listMyHubScripts(),
      ]);
      setShares(shareList);
      setHubScripts(hubList);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : '获取记录失败，请稍后重试');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    document.title = '我的管理 · LiverGuard';
  }, []);

  useEffect(() => {
    if (user) {
      void fetchAll();
    }
  }, [user, fetchAll]);

  const filteredShares = useMemo(() => {
    const kw = query.trim().toLowerCase();
    if (!kw) return shares;
    return shares.filter(
      (item) =>
        item.title.toLowerCase().includes(kw) ||
        item.code.toLowerCase().includes(kw) ||
        (item.description ?? '').toLowerCase().includes(kw) ||
        item.tags.some((t) => t.toLowerCase().includes(kw)),
    );
  }, [shares, query]);

  const filteredHub = useMemo(() => {
    const kw = query.trim().toLowerCase();
    if (!kw) return hubScripts;
    return hubScripts.filter(
      (item) =>
        item.title.toLowerCase().includes(kw) ||
        (item.description ?? '').toLowerCase().includes(kw) ||
        item.tags.some((t) => t.toLowerCase().includes(kw)),
    );
  }, [hubScripts, query]);

  const stats = useMemo(() => {
    const shareCount = shares.length;
    const hubCount = hubScripts.length;
    const downloads =
      shares.reduce((sum, i) => sum + i.downloadCount, 0) +
      hubScripts.reduce((sum, i) => sum + i.downloadCount, 0);
    return { shareCount, hubCount, downloads };
  }, [shares, hubScripts]);

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`已复制${label}`);
    } catch {
      toast.error('复制失败，请手动复制');
    }
  };

  const confirmPendingDelete = async () => {
    if (!pendingDelete) return;
    setDeleting(true);
    try {
      if (pendingDelete.kind === 'share') {
        await api.deleteShare(pendingDelete.code);
        setShares((prev) => prev.filter((item) => item.code !== pendingDelete.code));
        toast.success(`已撤回分享 LG-${pendingDelete.code}`);
      } else {
        await api.deleteHubScript(pendingDelete.id);
        setHubScripts((prev) => prev.filter((item) => item.id !== pendingDelete.id));
        toast.success(`已下架广场脚本「${pendingDelete.title}」`);
      }
      setPendingDelete(null);
    } catch (err) {
      toast.error(err instanceof ApiError ? err.message : '操作失败，请重试');
    } finally {
      setDeleting(false);
    }
  };

  if (authLoading) {
    return <div className="mt-4 h-52 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />;
  }

  if (!user) {
    return (
      <div className="lg-card mx-auto mt-12 max-w-md p-9 text-center" style={{ boxShadow: 'var(--shadow)' }}>
        <div
          className="mx-auto mb-4 flex h-11 w-11 items-center justify-center rounded-xl"
          style={{ background: 'var(--bg2)', color: 'var(--ink)' }}
        >
          <Share2 className="h-5 w-5" />
        </div>
        <h1 className="m-0 mb-2 text-[20px] font-semibold tracking-[-0.015em] text-[var(--ink)]">
          登录管理你的脚本
        </h1>
        <p className="m-0 mb-6 text-[14px] leading-relaxed text-[var(--ink2)]">
          使用与 LiverGuard 桌面端相同的账号登录，即可在线查看分享短链、统计导入次数并随时撤回或下架。
        </p>
        <button type="button" onClick={() => login('/me')} className="lg-btn">
          <LogIn className="h-4 w-4" />
          前往登录
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-7 pt-4">
      {/* Profile header + hairline metrics */}
      <section className="flex flex-col justify-between gap-6 border-b border-[var(--line)] pb-6 md:flex-row md:items-center">
        <div className="flex items-center gap-3.5">
          {user.avatarUrl ? (
            <img
              src={user.avatarUrl}
              alt={user.displayName || user.username}
              className="h-12 w-12 rounded-full border border-[var(--line)] object-cover"
            />
          ) : (
            <span
              className="flex h-12 w-12 items-center justify-center rounded-full text-[17px] font-semibold"
              style={{ background: 'var(--btn)', color: 'var(--btn-ink)' }}
            >
              {(user.displayName || user.username || '?').slice(0, 1).toUpperCase()}
            </span>
          )}
          <div>
            <h1 className="m-0 text-[22px] font-bold tracking-[-0.02em] text-[var(--ink)]">
              {user.displayName || user.username}
            </h1>
            <p className="mt-0.5 mb-0 text-[13px] text-[var(--ink3)]">
              @{user.username}
              {user.email ? ` · ${user.email}` : ''}
            </p>
          </div>
        </div>

        <div className="lg-hairline-grid grid-cols-3 md:w-[320px]">
          <div className="px-4 py-2.5 text-center">
            <div className="text-[18px] font-bold text-[var(--ink)]">{stats.shareCount}</div>
            <div className="text-[11.5px] text-[var(--ink3)]">在线分享</div>
          </div>
          <div className="px-4 py-2.5 text-center">
            <div className="text-[18px] font-bold text-[var(--ink)]">{stats.hubCount}</div>
            <div className="text-[11.5px] text-[var(--ink3)]">广场发布</div>
          </div>
          <div className="px-4 py-2.5 text-center">
            <div className="text-[18px] font-bold text-[var(--ink)]">{stats.downloads}</div>
            <div className="text-[11.5px] text-[var(--ink3)]">累计导入</div>
          </div>
        </div>
      </section>

      {/* Segmented tabs + search */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <Tabs value={tab} onValueChange={(v) => setTab(v as MeTab)}>
          <TabsList>
            <TabsTrigger value="shares">我的分享 ({shares.length})</TabsTrigger>
            <TabsTrigger value="hub">我的广场发布 ({hubScripts.length})</TabsTrigger>
          </TabsList>
        </Tabs>

        <div className="flex items-center gap-2">
          <div className="relative flex-1 sm:w-64">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[var(--ink3)]" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="按标题、分享码或标签筛选…"
              className="lg-input h-[36px] w-full pr-3 pl-9 text-[13.5px]"
            />
          </div>

          <button
            type="button"
            onClick={() => void fetchAll()}
            disabled={loading}
            title="刷新"
            aria-label="刷新"
            className="lg-icon-btn h-[36px] w-[36px]"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin' : ''}`} />
          </button>
        </div>
      </div>

      {error && (
        <div
          className="rounded-xl border px-4 py-3 text-sm"
          style={{ background: 'var(--danger-bg)', borderColor: 'var(--danger-line)', color: 'var(--danger)' }}
        >
          {error}
        </div>
      )}

      {tab === 'shares' ? (
        loading && shares.length === 0 ? (
          <div className="space-y-3">
            <div className="h-28 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />
            <div className="h-28 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />
          </div>
        ) : filteredShares.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-[var(--line)] bg-[var(--card)] px-6 py-14 text-center">
            <p className="m-0 text-[15px] font-medium text-[var(--ink)]">
              {shares.length === 0 ? '你还没有发布过在线分享' : '没有匹配的分享记录'}
            </p>
            <p className="mt-2 mb-0 text-[13.5px] text-[var(--ink3)]">
              {shares.length === 0
                ? '在 LiverGuard 桌面端打开任意脚本，点击「在线分享」即可生成短链并显示在这里。'
                : '试试换一个关键字筛选。'}
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {filteredShares.map((item) => {
              const displayCode = `LG-${item.code}`;
              const sharePageUrl = `${window.location.origin}/s/${item.code}`;

              return (
                <article key={item.code} className="lg-card p-5">
                  <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                    <div className="min-w-0 flex-1 space-y-2">
                      <div className="flex flex-wrap items-center gap-2">
                        <Link
                          to={`/s/${item.code}`}
                          className="truncate text-[16px] font-semibold text-[var(--ink)] no-underline hover:underline"
                        >
                          {item.title}
                        </Link>
                        <span className="lg-badge font-mono text-[11.5px]">{displayCode}</span>
                        <span
                          className="rounded-full border px-2 py-0.5 text-[11px] font-medium"
                          style={
                            item.expired
                              ? { background: 'var(--danger-bg)', borderColor: 'var(--danger-line)', color: 'var(--danger)' }
                              : { background: 'var(--ok-bg)', borderColor: 'var(--ok-line)', color: 'var(--ok)' }
                          }
                        >
                          {item.expired ? '已过期' : '有效中'}
                        </span>
                      </div>

                      {item.description && (
                        <p className="m-0 line-clamp-2 text-[13.5px] leading-relaxed text-[var(--ink2)]">
                          {item.description}
                        </p>
                      )}

                      <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[12px] text-[var(--ink3)]">
                        <span>节点 {item.nodeCount}</span>
                        <span>目标 {item.targetCount}</span>
                        <span>导入 {item.downloadCount} 次</span>
                        <span>IR v{item.irVersion}</span>
                        <span>创建于 {formatDate(item.createdAt)}</span>
                        <span>有效期：{formatDate(item.expiresAt)}</span>
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center gap-1.5 lg:shrink-0">
                      <Link to={`/s/${item.code}`} className="lg-btn lg-btn-sm lg-btn-ghost">
                        <ExternalLink className="h-3.5 w-3.5" />
                        预览
                      </Link>
                      <button
                        type="button"
                        onClick={() => void copyText(sharePageUrl, '分享链接')}
                        className="lg-btn lg-btn-sm lg-btn-ghost"
                      >
                        <Link2 className="h-3.5 w-3.5" />
                        链接
                      </button>
                      <button
                        type="button"
                        onClick={() => void copyText(displayCode, `分享码 ${displayCode}`)}
                        className="lg-btn lg-btn-sm lg-btn-ghost"
                      >
                        <Copy className="h-3.5 w-3.5" />
                        分享码
                      </button>

                      <button
                        type="button"
                        onClick={() => setPendingDelete({ kind: 'share', code: item.code, title: item.title })}
                        className="lg-btn lg-btn-sm lg-btn-danger"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        撤回
                      </button>
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )
      ) : loading && hubScripts.length === 0 ? (
        <div className="h-28 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />
      ) : filteredHub.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[var(--line)] bg-[var(--card)] px-6 py-14 text-center">
          <p className="m-0 text-[15px] font-medium text-[var(--ink)]">
            {hubScripts.length === 0 ? '你还没有向社区广场发布过脚本' : '没有匹配的广场脚本'}
          </p>
          <p className="mt-2 mb-0 text-[13.5px] text-[var(--ink3)]">
            {hubScripts.length === 0
              ? '在 LiverGuard 桌面端选中脚本后点击「发布到广场」即可公开给社区用户使用。'
              : '试试换一个关键字筛选。'}
          </p>
        </div>
      ) : (
        <div className="space-y-3">
          {filteredHub.map((item) => {
            const hubUrl = `${window.location.origin}/hub/${item.id}`;

            return (
              <article key={item.id} className="lg-card p-5">
                <div className="flex flex-col justify-between gap-4 lg:flex-row lg:items-start">
                  <div className="min-w-0 flex-1 space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        to={`/hub/${item.id}`}
                        className="truncate text-[16px] font-semibold text-[var(--ink)] no-underline hover:underline"
                      >
                        {item.title}
                      </Link>
                      <span className="lg-badge font-mono text-[11.5px]">v{item.version}</span>
                    </div>

                    {item.description && (
                      <p className="m-0 line-clamp-2 text-[13.5px] leading-relaxed text-[var(--ink2)]">
                        {item.description}
                      </p>
                    )}

                    <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[12px] text-[var(--ink3)]">
                      <span>节点 {item.nodeCount}</span>
                      <span>目标 {item.targetCount}</span>
                      <span>导入 {item.downloadCount} 次</span>
                      <span>IR v{item.irVersion}</span>
                      <span>更新于 {formatDate(item.updatedAt)}</span>
                    </div>
                  </div>

                  <div className="flex flex-wrap items-center gap-1.5 lg:shrink-0">
                    <Link to={`/hub/${item.id}`} className="lg-btn lg-btn-sm lg-btn-ghost">
                      <ExternalLink className="h-3.5 w-3.5" />
                      查看详情
                    </Link>
                    <button
                      type="button"
                      onClick={() => void copyText(hubUrl, '广场链接')}
                      className="lg-btn lg-btn-sm lg-btn-ghost"
                    >
                      <Link2 className="h-3.5 w-3.5" />
                      复制链接
                    </button>

                    <button
                      type="button"
                      onClick={() => setPendingDelete({ kind: 'hub', id: item.id, title: item.title })}
                      className="lg-btn lg-btn-sm lg-btn-danger"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                      下架
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}

      <AlertDialog open={pendingDelete !== null} onOpenChange={(open) => !open && !deleting && setPendingDelete(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>
              {pendingDelete?.kind === 'share' ? '确认撤回该分享？' : '确认下架该广场脚本？'}
            </AlertDialogTitle>
            <AlertDialogDescription>
              {pendingDelete?.kind === 'share'
                ? `撤回后「${pendingDelete.title}」（LG-${pendingDelete.code}）的分享短链将立即失效，他人无法再预览或导入。`
                : pendingDelete
                  ? `下架后「${pendingDelete.title}」将从社区脚本广场移除，不影响已导入用户的本地副本。`
                  : ''}
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <AlertDialogCancel disabled={deleting}>取消</AlertDialogCancel>
            <AlertDialogAction
              disabled={deleting}
              onClick={(e) => {
                e.preventDefault();
                void confirmPendingDelete();
              }}
              className="lg-btn-danger-solid"
            >
              {deleting ? '处理中…' : pendingDelete?.kind === 'share' ? '确认撤回' : '确认下架'}
            </AlertDialogAction>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </div>
  );
}
