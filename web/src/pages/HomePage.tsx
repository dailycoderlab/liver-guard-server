import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowRight, Download, Globe, Shield, Workflow } from 'lucide-react';
import { toast } from 'sonner';
import { normalizeShareCode } from '@/api/client';
import { useAuth } from '@/context/AuthContext';

const GITHUB_REPO_URL = 'https://github.com/dailycoderlab/liver-guard';
const GITHUB_RELEASES_URL = 'https://github.com/dailycoderlab/liver-guard/releases/latest';

export function HomePage() {
  const [input, setInput] = useState('');
  const navigate = useNavigate();
  const { user, login } = useAuth();

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const code = normalizeShareCode(input);
    if (!code) {
      toast.error('请输入有效的分享码或分享链接');
      return;
    }
    navigate(`/s/${encodeURIComponent(code)}`);
  };

  return (
    <div className="space-y-20">
      {/* Editorial 2-column Hero (Magpie-inspired) */}
      <section className="grid items-center gap-12 pt-8 lg:grid-cols-[minmax(0,1.08fr)_minmax(0,0.92fr)] lg:gap-14 lg:pt-14">
        <div>
          <p className="lg-eyebrow mb-3">LiverGuard · Online Portal</p>
          <h1 className="m-0 mb-5 text-[clamp(36px,5.5vw,56px)] leading-[1.06] font-bold tracking-[-0.03em] text-[var(--ink)]">
            本地编排。
            <br />
            在线分享。
            <span className="block text-[var(--ink3)]">一键唤起执行。</span>
          </h1>
          <p className="mb-7 max-w-[30em] text-[17px] leading-[1.65] text-[var(--ink2)]">
            LiverGuard 是纯本地优先的跨平台桌面自动化工具。在这里浏览社区脚本广场、在线预览流程图与模板素材，点击即可通过{' '}
            <code className="rounded bg-[var(--code)] px-1.5 py-0.5 text-[13px] text-[var(--ink)]">
              liverguard://
            </code>{' '}
            直接导入桌面客户端运行。
          </p>

          <form onSubmit={handleSubmit} className="mb-5 flex max-w-[480px] flex-col gap-2 sm:flex-row">
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="输入分享码（如 LG-XXXXXX）或粘贴分享链接"
              className="lg-input flex-1 px-3.5"
            />
            <button type="submit" className="lg-btn shrink-0">
              查看脚本
              <ArrowRight className="h-4 w-4" />
            </button>
          </form>

          <div className="flex flex-wrap items-center gap-2.5">
            <Link to="/hub" className="lg-btn lg-btn-ghost">
              <Globe className="h-4 w-4" />
              浏览脚本广场
            </Link>
            <a
              href={GITHUB_RELEASES_URL}
              target="_blank"
              rel="noreferrer"
              className="lg-btn lg-btn-ghost"
            >
              <Download className="h-4 w-4" />
              下载桌面端
            </a>
          </div>

          <p className="mt-4 text-[13px] text-[var(--ink3)]">
            免费 ·{' '}
            <a
              href={GITHUB_REPO_URL}
              target="_blank"
              rel="noreferrer"
              className="text-[var(--ink2)] no-underline hover:underline"
            >
              开源
            </a>{' '}
            · macOS 14+ &amp; Windows 10+ ·{' '}
            {user ? (
              <Link to="/me" className="text-[var(--ink2)] no-underline hover:underline">
                进入我的管理
              </Link>
            ) : (
              <button
                type="button"
                onClick={() => login('/me')}
                className="cursor-pointer border-0 bg-transparent p-0 text-[13px] text-[var(--ink2)] hover:underline"
              >
                登录管理我的分享
              </button>
            )}
          </p>
        </div>

        {/* Clean architectural pipeline diagram card */}
        <div
          className="lg-card p-6 sm:p-7"
          style={{ boxShadow: 'var(--shadow)' }}
        >
          <div className="mb-5 flex items-center justify-between border-b border-[var(--line)] pb-3.5">
            <div className="flex items-center gap-2 text-[13px] font-medium text-[var(--ink)]">
              <Workflow className="h-4 w-4 text-[var(--ink2)]" />
              <span>工作流协作链路</span>
            </div>
            <span className="lg-badge font-mono">IR v3</span>
          </div>

          <div className="space-y-3">
            <div className="rounded-xl border border-[var(--line)] bg-[var(--bg)] p-4">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-[13.5px] font-semibold text-[var(--ink)]">1. 桌面端本地编排与取样</span>
                <span className="font-mono text-[11.5px] text-[var(--ink3)]">~/.liverguard</span>
              </div>
              <p className="m-0 text-[13px] leading-relaxed text-[var(--ink2)]">
                节点画布拖拽、OpenCV 模板匹配、拟人化轨迹与防休眠后台运行，核心数据全部留在本地。
              </p>
            </div>

            <div className="flex justify-center text-[13px] text-[var(--ink3)]">↓</div>

            <div className="rounded-xl border border-[var(--ink)]/25 bg-[var(--card)] p-4">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-[13.5px] font-semibold text-[var(--ink)]">2. 在线 Web 预览与分发</span>
                <span className="font-mono text-[11.5px] text-[var(--ink3)]">/hub · /s/:code</span>
              </div>
              <p className="m-0 text-[13px] leading-relaxed text-[var(--ink2)]">
                短链与广场页面直接展示只读流程图与模板缩略图，PNG 按 SHA-256 去重分发，支持随时撤回。
              </p>
            </div>

            <div className="flex justify-center text-[13px] text-[var(--ink3)]">↓</div>

            <div className="rounded-xl border border-[var(--line)] bg-[var(--bg)] p-4">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-[13.5px] font-semibold text-[var(--ink)]">3. 协议一键唤回本地导入</span>
                <span className="font-mono text-[11.5px] text-[var(--ink3)]">liverguard://</span>
              </div>
              <p className="m-0 text-[13px] leading-relaxed text-[var(--ink2)]">
                点击网页按钮即可唤起桌面端校验落盘并自动打开，重名自动加后缀，绝不静默覆盖本地脚本。
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* Hairline 3-column feature grid (signature Magpie pattern) */}
      <section>
        <p className="lg-eyebrow mb-2.5">设计原则</p>
        <h2 className="m-0 mb-3 text-[clamp(26px,3.6vw,36px)] leading-[1.12] font-semibold tracking-[-0.025em] text-[var(--ink)]">
          克制、清晰，各司其职。
        </h2>
        <p className="mb-8 max-w-[36em] text-[16px] text-[var(--ink2)]">
          桌面端专注低延迟截图识别与稳定挂机，在线服务专注浏览、分享与管理，互不拖累发版节奏。
        </p>

        <div className="lg-hairline-grid grid-cols-1 md:grid-cols-3">
          <div className="p-7">
            <h3 className="m-0 mb-2 text-[16px] font-semibold tracking-[-0.01em] text-[var(--ink)]">
              只读画布即开即看
            </h3>
            <p className="m-0 text-[14.5px] leading-relaxed text-[var(--ink2)]">
              无需先下载导入，在浏览器里就能缩放查看完整节点连线、分支出口与每个目标的模板截图。
            </p>
          </div>
          <div className="p-7">
            <h3 className="m-0 mb-2 text-[16px] font-semibold tracking-[-0.01em] text-[var(--ink)]">
              端到端协议打通
            </h3>
            <p className="m-0 text-[14.5px] leading-relaxed text-[var(--ink2)]">
              支持 <code>liverguard://import</code> 与 <code>liverguard://hub</code> 协议直接唤起本地客户端，也支持复制分享码手动导入。
            </p>
          </div>
          <div className="p-7">
            <h3 className="m-0 mb-2 text-[16px] font-semibold tracking-[-0.01em] text-[var(--ink)]">
              本地执行，隐私可控
            </h3>
            <p className="m-0 text-[14.5px] leading-relaxed text-[var(--ink2)]">
              屏幕截图与鼠标键盘注入仅在本机完成；Webhook 密钥永不上传，已分享记录可随时一键撤回。
            </p>
          </div>
        </div>
      </section>

      {/* Clean final platform strip */}
      <section className="border-t border-[var(--line)] pt-14 text-center">
        <div
          className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl"
          style={{ background: 'var(--btn)', color: 'var(--btn-ink)' }}
        >
          <Shield className="h-6 w-6" />
        </div>
        <h2 className="m-0 mb-2 text-[clamp(24px,3.2vw,32px)] font-semibold tracking-[-0.02em] text-[var(--ink)]">
          挂机护肝不费心。
        </h2>
        <p className="mx-auto mb-6 max-w-[28em] text-[15px] text-[var(--ink2)]">
          免费、开源、原生 Rust + Tauri 桌面客户端，macOS 与 Windows 共用同一套识别与执行引擎。
        </p>
        <div className="flex flex-wrap justify-center gap-3">
          <a
            href={GITHUB_RELEASES_URL}
            target="_blank"
            rel="noreferrer"
            className="lg-btn"
          >
            <Download className="h-4 w-4" />
            前往下载最新版
          </a>
          <Link to="/hub" className="lg-btn lg-btn-ghost">
            逛逛脚本广场
          </Link>
        </div>
      </section>
    </div>
  );
}
