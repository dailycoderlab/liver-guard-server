import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  Download,
  ExternalLink,
  History,
  Link2,
} from 'lucide-react';
import { toast } from 'sonner';
import { api, ApiError } from '@/api/client';
import type { HubScriptDetailResponse } from '@/api/types';
import { FlowPreview } from '@/components/FlowPreview';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';

const GITHUB_RELEASES_URL = 'https://github.com/dailycoderlab/liver-guard/releases/latest';

function formatDateTime(iso: string): string {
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

export function HubDetailPage() {
  const { id = '' } = useParams();
  const [detail, setDetail] = useState<HubScriptDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [launchedDesktop, setLaunchedDesktop] = useState(false);
  const [zoomAsset, setZoomAsset] = useState<{ name: string; url: string } | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    setLaunchedDesktop(false);

    api
      .getHubScript(id)
      .then((data) => {
        if (!cancelled) {
          setDetail(data);
          document.title = `${data.title} · LiverGuard 脚本广场`;
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setError(err instanceof ApiError ? err.message : '加载脚本详情失败，请稍后重试');
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [id]);

  const targetCards = useMemo(() => {
    if (!detail) return [];
    const assetBySha = new Map(detail.assets.map((a) => [a.sha256, a]));
    const targets = detail.ir?.targets ?? {};
    return Object.entries(targets).map(([name, target]) => {
      const asset = target.asset ? assetBySha.get(target.asset) : undefined;
      return {
        name,
        kind: target.kind || (asset ? 'template' : 'point'),
        threshold: typeof target.threshold === 'number' ? target.threshold : undefined,
        asset,
      };
    });
  }, [detail]);

  const copyLink = async () => {
    try {
      await navigator.clipboard.writeText(window.location.href);
      toast.success('已复制广场脚本链接');
    } catch {
      toast.error('复制失败，请手动复制地址栏');
    }
  };

  if (loading) {
    return (
      <div className="space-y-4 pt-4">
        <div className="h-44 animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />
        <div className="h-[460px] animate-pulse rounded-2xl border border-[var(--line)] bg-[var(--card)]" />
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="lg-card mx-auto mt-10 max-w-md p-8 text-center">
        <div
          className="mx-auto mb-4 flex h-11 w-11 items-center justify-center rounded-full"
          style={{ background: 'var(--danger-bg)', color: 'var(--danger)' }}
        >
          <AlertTriangle className="h-5 w-5" />
        </div>
        <h1 className="m-0 mb-2 text-[19px] font-semibold text-[var(--ink)]">脚本不存在</h1>
        <p className="m-0 mb-6 text-[14px] text-[var(--ink2)]">
          {error || '该脚本可能已被作者下架或链接有误。'}
        </p>
        <Link to="/hub" className="lg-btn lg-btn-sm lg-btn-ghost">
          <ArrowLeft className="h-3.5 w-3.5" />
          返回脚本广场
        </Link>
      </div>
    );
  }

  const deepLink = `liverguard://hub/${detail.id}`;

  return (
    <div className="space-y-8 pt-2">
      <div>
        <Link
          to="/hub"
          className="inline-flex items-center gap-1.5 text-[13px] text-[var(--ink3)] no-underline transition-colors hover:text-[var(--ink)]"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          返回脚本广场
        </Link>
      </div>

      {/* Header */}
      <section className="space-y-6">
        <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-start">
          <div className="min-w-0 flex-1 space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="lg-badge font-mono">v{detail.version}</span>
              <span className="lg-badge font-mono">IR v{detail.irVersion}</span>
              <span className="text-[13px] text-[var(--ink3)]">累计导入 {detail.downloadCount} 次</span>
            </div>

            <h1 className="m-0 text-[clamp(26px,3.6vw,36px)] leading-[1.15] font-bold tracking-[-0.025em] text-[var(--ink)]">
              {detail.title}
            </h1>

            <div className="flex items-center gap-2 text-[13.5px] text-[var(--ink2)]">
              {detail.authorAvatar ? (
                <img
                  src={detail.authorAvatar}
                  alt={detail.authorName}
                  className="h-5 w-5 rounded-full object-cover"
                />
              ) : (
                <span className="flex h-5 w-5 items-center justify-center rounded-full bg-[var(--bg2)] text-[10px] font-semibold text-[var(--ink2)]">
                  {(detail.authorName || '?').slice(0, 1).toUpperCase()}
                </span>
              )}
              <span>{detail.authorName}</span>
            </div>

            <p className="m-0 max-w-3xl whitespace-pre-wrap text-[15px] leading-[1.65] text-[var(--ink2)]">
              {detail.description?.trim() || '作者暂未填写脚本简介。'}
            </p>

            {detail.changelog?.trim() && (
              <div className="max-w-2xl rounded-xl border border-[var(--line)] bg-[var(--code)] px-4 py-3 text-[13.5px] text-[var(--ink2)]">
                <div className="mb-1 flex items-center gap-1.5 text-[12px] font-medium text-[var(--ink3)]">
                  <History className="h-3.5 w-3.5" />
                  v{detail.version} 更新说明
                </div>
                <p className="m-0 whitespace-pre-wrap leading-relaxed">{detail.changelog}</p>
              </div>
            )}

            {detail.tags.length > 0 && (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {detail.tags.map((tag) => (
                  <Link key={tag} to={`/hub?tag=${encodeURIComponent(tag)}`} className="lg-chip">
                    {tag}
                  </Link>
                ))}
              </div>
            )}
          </div>

          <div className="flex w-full shrink-0 flex-col gap-2.5 lg:w-64">
            <a
              href={deepLink}
              onClick={() => setLaunchedDesktop(true)}
              className="lg-btn w-full"
            >
              <ExternalLink className="h-4 w-4" />
              导入到桌面端
            </a>

            <button
              type="button"
              onClick={() => void copyLink()}
              className="lg-btn lg-btn-sm lg-btn-ghost w-full"
            >
              <Link2 className="h-3.5 w-3.5" />
              复制页面链接
            </button>
          </div>
        </div>

        {launchedDesktop && (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[var(--line)] bg-[var(--bg2)] px-4 py-3 text-[13px] text-[var(--ink2)]">
            <span>已尝试唤起本机 LiverGuard 客户端导入该脚本。若无反应，请确认已安装最新版本客户端。</span>
            <a
              href={GITHUB_RELEASES_URL}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 font-medium text-[var(--ink)] underline underline-offset-2"
            >
              <Download className="h-3.5 w-3.5" />
              下载客户端
            </a>
          </div>
        )}

        {/* 1px hairline metadata strip */}
        <div className="lg-hairline-grid grid-cols-2 sm:grid-cols-4">
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">节点数</div>
            <div className="mt-0.5 text-[15px] font-semibold text-[var(--ink)]">{detail.nodeCount}</div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">模板目标</div>
            <div className="mt-0.5 text-[15px] font-semibold text-[var(--ink)]">{detail.targetCount}</div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">录制分辨率</div>
            <div className="mt-0.5 truncate text-[14px] font-medium text-[var(--ink)]">
              {detail.resolutionHint || '未指定'}
            </div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">最近更新</div>
            <div className="mt-0.5 truncate text-[14px] font-medium text-[var(--ink)]">
              {formatDateTime(detail.updatedAt)}
            </div>
          </div>
        </div>
      </section>

      {/* Read-only Flow Preview */}
      <section className="space-y-3">
        <div className="flex items-baseline justify-between">
          <h2 className="m-0 text-[16px] font-semibold text-[var(--ink)]">流程图预览</h2>
          <span className="text-[12.5px] text-[var(--ink3)]">支持滚轮缩放与拖拽画布</span>
        </div>
        <FlowPreview ir={detail.ir} assets={detail.assets} />
      </section>

      {/* Targets */}
      {targetCards.length > 0 && (
        <section className="space-y-3">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h2 className="m-0 text-[16px] font-semibold text-[var(--ink)]">
              目标素材（{targetCards.length}）
            </h2>
            <span className="text-[12.5px] text-[var(--ink3)]">
              导入后若因分辨率差异匹配偏低，可在客户端内重录对应模板
            </span>
          </div>

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4">
            {targetCards.map((item) => (
              <div key={item.name} className="lg-card overflow-hidden">
                {item.asset ? (
                  <button
                    type="button"
                    onClick={() => setZoomAsset({ name: item.name, url: item.asset!.url })}
                    className="group flex h-28 w-full cursor-pointer items-center justify-center border-0 bg-[var(--bg2)] p-2.5"
                  >
                    <img
                      src={item.asset.url}
                      alt={item.name}
                      loading="lazy"
                      className="max-h-full max-w-full rounded object-contain transition-transform group-hover:scale-105"
                    />
                  </button>
                ) : (
                  <div className="flex h-28 items-center justify-center bg-[var(--bg2)] text-[12px] text-[var(--ink3)]">
                    坐标点目标
                  </div>
                )}
                <div className="border-t border-[var(--line)] px-3 py-2.5">
                  <div className="truncate text-[13px] font-medium text-[var(--ink)]" title={item.name}>
                    {item.name}
                  </div>
                  <div className="mt-0.5 flex items-center justify-between text-[11.5px] text-[var(--ink3)]">
                    <span>{item.asset ? `${item.asset.width}×${item.asset.height}` : item.kind}</span>
                    {item.threshold !== undefined && <span>阈值 {item.threshold}</span>}
                  </div>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      <Dialog open={zoomAsset !== null} onOpenChange={(open) => !open && setZoomAsset(null)}>
        <DialogContent aria-describedby={undefined} className="w-[calc(100vw-32px)] max-w-3xl">
          <DialogHeader>
            <DialogTitle className="truncate">{zoomAsset?.name}</DialogTitle>
          </DialogHeader>
          {zoomAsset && (
            <img
              src={zoomAsset.url}
              alt={zoomAsset.name}
              className="mx-auto max-h-[75vh] max-w-full rounded-lg bg-[var(--bg2)] object-contain"
            />
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
