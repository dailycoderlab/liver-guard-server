import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  AlertTriangle,
  ArrowLeft,
  Copy,
  Download,
  ExternalLink,
  Link2,
} from 'lucide-react';
import { toast } from 'sonner';
import { api, ApiError } from '@/api/client';
import type { ShareDetailResponse } from '@/api/types';
import { FlowPreview } from '@/components/FlowPreview';
import { Dialog, DialogContent, DialogHeader, DialogTitle } from '@/components/ui/dialog';

const GITHUB_RELEASES_URL = 'https://github.com/dailycoderlab/liver-guard/releases/latest';

function formatDateTime(iso: string | null): string {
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

export function SharePage() {
  const { code = '' } = useParams();
  const [share, setShare] = useState<ShareDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ status: number; message: string } | null>(null);
  const [launchedDesktop, setLaunchedDesktop] = useState(false);
  const [zoomAsset, setZoomAsset] = useState<{ name: string; url: string } | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    setLaunchedDesktop(false);

    api
      .getShare(code)
      .then((data) => {
        if (!cancelled) {
          setShare(data);
          document.title = `${data.title} · LiverGuard 脚本分享`;
        }
      })
      .catch((err) => {
        if (!cancelled) {
          if (err instanceof ApiError) {
            setError({ status: err.status, message: err.message });
          } else {
            setError({ status: 500, message: '加载分享信息失败，请稍后重试' });
          }
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [code]);

  const targetCards = useMemo(() => {
    if (!share) return [];
    const assetBySha = new Map(share.assets.map((a) => [a.sha256, a]));
    const targets = share.ir?.targets ?? {};
    return Object.entries(targets).map(([name, target]) => {
      const asset = target.asset ? assetBySha.get(target.asset) : undefined;
      return {
        name,
        kind: target.kind || (asset ? 'template' : 'point'),
        threshold: typeof target.threshold === 'number' ? target.threshold : undefined,
        asset,
      };
    });
  }, [share]);

  const copyText = async (text: string, label: string) => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(`已复制${label}`);
    } catch {
      toast.error('复制失败，请手动选中复制');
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

  if (error || !share) {
    const isExpired = error?.status === 410;
    return (
      <div className="lg-card mx-auto mt-10 max-w-md p-8 text-center">
        <div
          className="mx-auto mb-4 flex h-11 w-11 items-center justify-center rounded-full"
          style={{ background: 'var(--danger-bg)', color: 'var(--danger)' }}
        >
          <AlertTriangle className="h-5 w-5" />
        </div>
        <h1 className="m-0 mb-2 text-[19px] font-semibold text-[var(--ink)]">
          {isExpired ? '分享已过期' : '分享不存在'}
        </h1>
        <p className="m-0 mb-6 text-[14px] text-[var(--ink2)]">
          {error?.message || '找不到对应的脚本分享记录，可能已被作者撤回或链接有误。'}
        </p>
        <Link to="/" className="lg-btn lg-btn-sm lg-btn-ghost">
          <ArrowLeft className="h-3.5 w-3.5" />
          返回首页
        </Link>
      </div>
    );
  }

  const displayCode = `LG-${share.code}`;
  const deepLink = `liverguard://import/${share.code}`;
  const pageUrl = `${window.location.origin}/s/${share.code}`;
  const envHint = [share.osHint, share.resolutionHint].filter(Boolean).join(' · ') || '未指定';

  return (
    <div className="space-y-8 pt-2">
      <div>
        <Link
          to="/"
          className="inline-flex items-center gap-1.5 text-[13px] text-[var(--ink3)] no-underline transition-colors hover:text-[var(--ink)]"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          返回首页
        </Link>
      </div>

      {/* Editorial Header */}
      <section className="space-y-6">
        <div className="flex flex-col justify-between gap-6 lg:flex-row lg:items-start">
          <div className="min-w-0 flex-1 space-y-3">
            <div className="flex flex-wrap items-center gap-2">
              <span className="lg-badge font-mono text-[var(--ink)]">{displayCode}</span>
              <span className="lg-badge font-mono">IR v{share.irVersion}</span>
              <span className="text-[13px] text-[var(--ink3)]">已导入 {share.downloadCount} 次</span>
            </div>

            <h1 className="m-0 text-[clamp(26px,3.6vw,36px)] leading-[1.15] font-bold tracking-[-0.025em] text-[var(--ink)]">
              {share.title}
            </h1>

            <p className="m-0 max-w-3xl whitespace-pre-wrap text-[15px] leading-[1.65] text-[var(--ink2)]">
              {share.description?.trim() || '作者暂未填写脚本简介。'}
            </p>

            {share.tags.length > 0 && (
              <div className="flex flex-wrap gap-1.5 pt-1">
                {share.tags.map((tag) => (
                  <span key={tag} className="lg-chip cursor-default">
                    {tag}
                  </span>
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
              在 LiverGuard 中打开
            </a>

            <div className="grid grid-cols-2 gap-2">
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
                onClick={() => void copyText(pageUrl, '分享链接')}
                className="lg-btn lg-btn-sm lg-btn-ghost"
              >
                <Link2 className="h-3.5 w-3.5" />
                复制链接
              </button>
            </div>
          </div>
        </div>

        {launchedDesktop && (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[var(--line)] bg-[var(--bg2)] px-4 py-3 text-[13px] text-[var(--ink2)]">
            <span>
              已尝试唤起本机 LiverGuard 客户端。若浏览器无反应，可复制分享码{' '}
              <strong className="font-mono text-[var(--ink)]">{displayCode}</strong> 在客户端手动导入。
            </span>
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
            <div className="mt-0.5 text-[15px] font-semibold text-[var(--ink)]">{share.nodeCount}</div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">模板目标</div>
            <div className="mt-0.5 text-[15px] font-semibold text-[var(--ink)]">{share.targetCount}</div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">录制环境</div>
            <div className="mt-0.5 truncate text-[14px] font-medium text-[var(--ink)]">{envHint}</div>
          </div>
          <div className="px-4 py-3.5">
            <div className="text-[12px] text-[var(--ink3)]">有效期</div>
            <div className="mt-0.5 truncate text-[14px] font-medium text-[var(--ink)]">
              {formatDateTime(share.expiresAt)}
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
        <FlowPreview ir={share.ir} assets={share.assets} />
      </section>

      {/* Targets */}
      {targetCards.length > 0 && (
        <section className="space-y-3">
          <div className="flex flex-wrap items-baseline justify-between gap-2">
            <h2 className="m-0 text-[16px] font-semibold text-[var(--ink)]">
              目标素材（{targetCards.length}）
            </h2>
            <span className="text-[12.5px] text-[var(--ink3)]">
              不同分辨率/语言环境导入后可在客户端中重录对应模板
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
