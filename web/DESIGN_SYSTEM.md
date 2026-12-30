# LiverGuard Online Web UI 设计规范

本文档定义 `liver-guard-server/web` 在线服务的统一视觉语言、配色变量、排版规则与组件选型约定，借鉴 `yetone/magpie`（usemagpie.ai）的极简黑白灰编辑风格，供后续新增页面（脚本广场迭代、手机远程看板、账号中心、文档等）保持视觉一致。

## 1. 设计原则

- **克制黑白灰，拒绝廉价霓虹渐变**：以高对比单色（墨黑 / 纯白 / 中性灰）为基底，不做大面积彩色渐变背景或花哨发光特效。
- **浅色优先 + 三态主题**：默认跟随系统（`system`），支持 `light` / `dark` 无闪烁切换（`<html data-theme="light|dark">`，首屏由 `index.html` 内联脚本在绘制前注入）。
- **清晰的排版层级与留白**：大标题紧凑字距（`-0.025em ~ -0.03em`），主句用 `--ink`、补充句用 `--ink3` 形成呼吸感；区块间留足垂直间距，不堆砌边框嵌套。
- **1px 发丝线网格与分段胶囊**：信息总览、特性介绍、指标条优先用 `1px` 发丝线网格（`.lg-hairline-grid`）；切换类交互（排序、Tab）优先用分段胶囊（`.lg-seg`）。
- **语义色仅用于状态反馈**：绿色（`--ok`）只表示有效/成功出口，红色（`--danger`）只表示失败出口、过期状态或破坏性操作确认（撤回/下架）。

## 2. CSS 变量（定义在 `src/index.css`）

| 变量 | 浅色 (`light`) | 深色 (`dark`) | 用途 |
| --- | --- | --- | --- |
| `--bg` | `#fafafa` | `#0b0b0c` | 页面主背景 |
| `--bg2` | `#f1f1f2` | `#121214` | 次级表面（分段底槽、画布背景、缩略图底色） |
| `--card` | `#ffffff` | `#161618` | 卡片、弹窗、流程图节点表面 |
| `--ink` | `#111112` | `#f2f2f3` | 主标题、主正文 |
| `--ink2` | `#4a4a50` | `#b3b3ba` | 次级正文、导航链接、辅助图标 |
| `--ink3` | `#85858c` | `#7a7a82` | 眉标、时间/计数元信息、占位符 |
| `--line` | `#e4e4e7` | `#26262a` | 1px 边框与发丝线分割 |
| `--btn` / `--btn-ink` | `#111112` / `#fafafa` | `#f2f2f3` / `#0b0b0c` | 高对比主按钮背景与文字 |
| `--code` | `#f4f4f5` | `#151517` | 代码片段、版本号/分享码徽章、更新说明底色 |
| `--ok` / `--ok-bg` / `--ok-line` | `#15803d` / `#f0fdf4` / `#bbf7d0` | `#4ade80` / 12% / 28% | 有效状态、成功出口 |
| `--danger` / `--danger-bg` / `--danger-line` | `#dc2626` / `#fef2f2` / `#fecaca` | `#f87171` / 12% / 28% | 错误提示、失败出口、撤回/下架操作 |
| `--shadow` | 柔和冷灰阴影 | 深色大弥散阴影 | 卡片悬停、弹窗、Hero 展示卡 |

**禁止在页面组件中写死 `bg-slate-900`、`text-white`、`bg-emerald-500` 等脱离主题变量的硬编码颜色**（除红色实心破坏性按钮文字 `#ffffff` 或遮罩 `bg-black/65` 外），一律通过 `var(--*)` 保证浅色/深色模式自动适配。

## 3. 布局与排版规范

- **主容器**：`.lg-wrap`（`max-width: 1080px`，左右 `24px` 内边距）。
- **顶栏**：`.lg-nav`（高度 `60px`，`sticky top-0`，`backdrop-filter: saturate(1.4) blur(14px)`，页面滚动后自动显示底边 `1px` 分割线）。
- **眉标（Eyebrow）**：`.lg-eyebrow`（`12px`、大写、`letter-spacing: 0.06em`、`--ink3`）。
- **标题字号**：
  - 首页 Hero 主标题：`clamp(36px, 5.5vw, 56px)`，`line-height: 1.06`，`font-weight: 700`；
  - 子页主标题（`/hub`、`/s/:code`、`/hub/:id`）：`clamp(26px, 3.6vw, 38px)`，`font-weight: 700`；
  - 区块二级标题：`16px`（详情页）或 `clamp(26px, 3.6vw, 36px)`（营销区块）。
- **等宽元素**：分享码（`LG-XXXXXX`）、版本号（`v1`）、IR 版本（`IR v3`）、`liverguard://` 协议名均使用 `font-mono` + `.lg-badge` 或 `bg-[var(--code)]`。

## 4. 基础样式原语（`src/index.css`）

- **按钮**：`.lg-btn`（主按钮，40px 高，10px 圆角）、`.lg-btn-sm`（34px 高，8px 圆角）、`.lg-btn-ghost`（细边框次按钮）、`.lg-btn-danger` / `.lg-btn-danger-solid`（破坏性操作）、`.lg-icon-btn`（34×34 图标按钮）。
- **卡片**：`.lg-card`（16px 圆角 + 1px `--line`）；可点击卡片追加 `.lg-card-hover`（悬停边框加深 + `--shadow` + `-1px` 微抬升）。
- **发丝线网格**：`.lg-hairline-grid`（`gap: 1px; background: var(--line)`，配合 `grid-cols-*`）。
- **分段控制器**：`.lg-seg`（`role="tablist"`，激活项设置 `aria-selected="true"`）。
- **标签胶囊**：`.lg-chip` / `.lg-chip-active`。
- **输入框**：`.lg-input`（40px 高，聚焦时中性灰柔和外环）。

## 5. 组件库使用约定

- **优先使用成熟开源组件库，不重复造复杂交互轮子**（弹窗、下拉菜单、确认框、Tooltip、Toast、表单控件、复杂选择器等）。
- **首选技术栈**：`shadcn/ui`（基于 **Radix UI** 原语 + Tailwind CSS，与桌面端现有的 `@radix-ui/*` 保持同源，视觉与本规范的黑白灰体系天然契合）+ **`sonner`**（Toast 提示）+ **`lucide-react`**（线性图标）。
- **已内置的可复用组件目录（`src/components/ui/`）**：
  - `dialog.tsx`（`@radix-ui/react-dialog`：模态弹窗、图片放大预览）
  - `alert-dialog.tsx`（`@radix-ui/react-alert-dialog`：撤回/下架等破坏性确认弹窗）
  - `tabs.tsx`（`@radix-ui/react-tabs`：分段胶囊 Tab 切换）
  - `sonner.tsx`（`sonner`：全局 Toast 提示，业务直接 `import { toast } from 'sonner'`）
  - `src/lib/utils.ts`（`cn()`：`clsx` + `tailwind-merge` 类名合并）
- 新增复杂交互组件时，直接引入对应的 Radix UI / shadcn 组件并用本文件的 `var(--*)` 变量着色，禁止手写易出无障碍/焦点/键盘 ESC 问题的原生弹窗或下拉菜单。
