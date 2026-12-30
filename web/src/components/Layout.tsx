import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet } from 'react-router-dom';
import { Download, LogOut, Monitor, Moon, Shield, Sun } from 'lucide-react';
import { toast } from 'sonner';
import { useAuth } from '@/context/AuthContext';
import { useTheme, type ThemeMode } from '@/hooks/useTheme';

const GITHUB_REPO_URL = 'https://github.com/dailycoderlab/liver-guard';
const GITHUB_RELEASES_URL = 'https://github.com/dailycoderlab/liver-guard/releases/latest';

const THEME_LABEL: Record<ThemeMode, string> = {
  system: '主题：跟随系统（点击切换）',
  light: '主题：浅色（点击切换）',
  dark: '主题：深色（点击切换）',
};

export function Layout() {
  const { user, loading, login, logout } = useAuth();
  const { mode, cycle } = useTheme();
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 8);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const handleLogout = async () => {
    await logout();
    toast.success('已退出登录');
  };

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    `text-[14px] transition-colors ${
      isActive ? 'font-medium text-[var(--ink)]' : 'text-[var(--ink2)] hover:text-[var(--ink)]'
    }`;

  return (
    <div className="flex min-h-screen flex-col">
      <header className={`lg-nav ${scrolled ? 'scrolled' : ''}`}>
        <div className="lg-wrap flex h-[60px] items-center gap-6">
          <Link
            to="/"
            className="flex items-center gap-2.5 text-[16.5px] font-semibold tracking-[-0.015em] text-[var(--ink)] no-underline"
          >
            <span
              className="flex h-6 w-6 items-center justify-center rounded-[7px]"
              style={{ background: 'var(--btn)', color: 'var(--btn-ink)' }}
            >
              <Shield className="h-3.5 w-3.5" />
            </span>
            <span>LiverGuard</span>
          </Link>

          <nav className="ml-auto hidden items-center gap-6 sm:flex">
            <NavLink to="/" end className={navLinkClass}>
              首页
            </NavLink>
            <NavLink to="/hub" className={navLinkClass}>
              脚本广场
            </NavLink>
            <NavLink to="/me" className={navLinkClass}>
              我的管理
            </NavLink>
            <a
              href={GITHUB_REPO_URL}
              target="_blank"
              rel="noreferrer"
              className="text-[14px] text-[var(--ink2)] no-underline transition-colors hover:text-[var(--ink)]"
            >
              GitHub
            </a>
          </nav>

          <div className="ml-auto flex items-center gap-2 sm:ml-0">
            <button
              type="button"
              onClick={cycle}
              title={THEME_LABEL[mode]}
              aria-label={THEME_LABEL[mode]}
              className="lg-icon-btn"
            >
              {mode === 'system' ? (
                <Monitor className="h-4 w-4" />
              ) : mode === 'light' ? (
                <Sun className="h-4 w-4" />
              ) : (
                <Moon className="h-4 w-4" />
              )}
            </button>

            <a
              href={GITHUB_RELEASES_URL}
              target="_blank"
              rel="noreferrer"
              className="lg-btn lg-btn-sm lg-btn-ghost hidden md:inline-flex"
            >
              <Download className="h-3.5 w-3.5" />
              下载客户端
            </a>

            {loading ? (
              <div
                className="h-[34px] w-16 animate-pulse rounded-lg"
                style={{ background: 'var(--bg2)' }}
              />
            ) : user ? (
              <div className="flex items-center gap-1.5">
                <Link
                  to="/me"
                  className="inline-flex h-[34px] items-center gap-2 rounded-lg border border-[var(--line)] bg-[var(--card)] px-2.5 text-[13px] font-medium text-[var(--ink)] no-underline transition-colors hover:bg-[var(--bg2)]"
                >
                  {user.avatarUrl ? (
                    <img
                      src={user.avatarUrl}
                      alt={user.displayName || user.username}
                      className="h-5 w-5 rounded-full object-cover"
                    />
                  ) : (
                    <span
                      className="flex h-5 w-5 items-center justify-center rounded-full text-[11px] font-semibold"
                      style={{ background: 'var(--btn)', color: 'var(--btn-ink)' }}
                    >
                      {(user.displayName || user.username || '?').slice(0, 1).toUpperCase()}
                    </span>
                  )}
                  <span className="max-w-[96px] truncate">{user.displayName || user.username}</span>
                </Link>
                <button
                  type="button"
                  onClick={() => void handleLogout()}
                  title="退出登录"
                  aria-label="退出登录"
                  className="lg-icon-btn"
                >
                  <LogOut className="h-3.5 w-3.5" />
                </button>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => login()}
                className="lg-btn lg-btn-sm"
              >
                登录
              </button>
            )}
          </div>
        </div>

        {/* Mobile secondary nav */}
        <div className="lg-wrap flex items-center gap-5 border-t border-[var(--line)] py-2 sm:hidden">
          <NavLink to="/" end className={navLinkClass}>
            首页
          </NavLink>
          <NavLink to="/hub" className={navLinkClass}>
            脚本广场
          </NavLink>
          <NavLink to="/me" className={navLinkClass}>
            我的管理
          </NavLink>
        </div>
      </header>

      <main className="lg-wrap w-full flex-1 pt-8 pb-20">
        <Outlet />
      </main>

      <footer className="border-t border-[var(--line)] py-7 text-[13px] text-[var(--ink3)]">
        <div className="lg-wrap flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
          <div className="flex flex-wrap items-center gap-x-5 gap-y-1.5">
            <Link to="/" className="text-[var(--ink2)] no-underline hover:text-[var(--ink)]">
              LiverGuard（护肝）
            </Link>
            <Link to="/hub" className="no-underline hover:text-[var(--ink)]">
              脚本广场
            </Link>
            <Link to="/me" className="no-underline hover:text-[var(--ink)]">
              我的管理
            </Link>
            <a
              href={GITHUB_RELEASES_URL}
              target="_blank"
              rel="noreferrer"
              className="no-underline hover:text-[var(--ink)]"
            >
              客户端下载
            </a>
            <a
              href={GITHUB_REPO_URL}
              target="_blank"
              rel="noreferrer"
              className="no-underline hover:text-[var(--ink)]"
            >
              GitHub
            </a>
          </div>
          <div>本地优先 · 跨平台可视化桌面自动化</div>
        </div>
      </footer>
    </div>
  );
}
