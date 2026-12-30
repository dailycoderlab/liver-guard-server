import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';

export function NotFoundPage() {
  return (
    <div className="lg-card mx-auto mt-12 max-w-md p-9 text-center">
      <div className="mb-2 font-mono text-[32px] font-bold text-[var(--ink3)]">404</div>
      <h1 className="m-0 mb-2 text-[19px] font-semibold text-[var(--ink)]">页面不存在</h1>
      <p className="m-0 mb-6 text-[14px] text-[var(--ink2)]">你访问的地址可能已移动或输入有误。</p>
      <Link to="/" className="lg-btn lg-btn-sm">
        <ArrowLeft className="h-3.5 w-3.5" />
        返回首页
      </Link>
    </div>
  );
}
