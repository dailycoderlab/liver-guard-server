import type { LucideIcon } from 'lucide-react';
import {
  Camera,
  CircleHelp,
  CircleStop,
  Clock,
  Eye,
  EyeOff,
  Hand,
  Keyboard,
  MessageSquare,
  MousePointerClick,
  MoveRight,
  Play,
  Repeat,
  RotateCcw,
  Split,
  Timer,
  Type,
  Variable,
  Waypoints,
} from 'lucide-react';

export type HandleTone = 'ok' | 'fail';

export interface HandleSpec {
  id: string;
  label: string;
  tone: HandleTone;
}

export interface NodeSpec {
  label: string;
  icon: LucideIcon;
  accentClass: string;
}

const FALLBACK_SPEC: NodeSpec = {
  label: '节点',
  icon: CircleHelp,
  accentClass: 'text-slate-300',
};

export const NODE_SPECS: Record<string, NodeSpec> = {
  start: { label: '开始', icon: Play, accentClass: 'text-emerald-400' },
  end: { label: '结束', icon: CircleStop, accentClass: 'text-slate-400' },
  tap: { label: '点击', icon: MousePointerClick, accentClass: 'text-sky-400' },
  longPress: { label: '长按', icon: Hand, accentClass: 'text-sky-400' },
  swipe: { label: '滑动', icon: MoveRight, accentClass: 'text-sky-400' },
  key: { label: '按键', icon: Keyboard, accentClass: 'text-sky-400' },
  text: { label: '输入文字', icon: Type, accentClass: 'text-sky-400' },
  log: { label: '日志', icon: MessageSquare, accentClass: 'text-sky-400' },
  snapshot: { label: '截图记录', icon: Camera, accentClass: 'text-sky-400' },
  sleep: { label: '等待时间', icon: Clock, accentClass: 'text-amber-400' },
  waitFor: { label: '等待出现', icon: Eye, accentClass: 'text-amber-400' },
  waitGone: { label: '等待消失', icon: EyeOff, accentClass: 'text-amber-400' },
  waitStable: { label: '等待画面稳定', icon: Timer, accentClass: 'text-amber-400' },
  if: { label: '条件分支', icon: Split, accentClass: 'text-fuchsia-400' },
  switch: { label: '多路分支', icon: Waypoints, accentClass: 'text-fuchsia-400' },
  loop: { label: '循环', icon: Repeat, accentClass: 'text-fuchsia-400' },
  retry: { label: '重试', icon: RotateCcw, accentClass: 'text-fuchsia-400' },
  setVar: { label: '设置变量', icon: Variable, accentClass: 'text-fuchsia-400' },
};

export function getNodeSpec(type: string): NodeSpec {
  return NODE_SPECS[type] ?? { ...FALLBACK_SPEC, label: type || '节点' };
}

const ok = (id: string, label: string): HandleSpec => ({ id, label, tone: 'ok' });
const fail = (id: string, label: string): HandleSpec => ({ id, label, tone: 'fail' });

export function outputHandles(type: string, data: Record<string, unknown> = {}): HandleSpec[] {
  switch (type) {
    case 'end':
      return [];
    case 'tap':
    case 'longPress':
    case 'swipe':
      return [ok('next', '下一步'), fail('fail', '失败')];
    case 'waitFor':
      return [ok('found', '出现'), fail('timeout', '超时')];
    case 'waitGone':
    case 'waitStable':
      return [ok('next', '下一步'), fail('timeout', '超时')];
    case 'if':
      return [ok('true', '是'), fail('false', '否')];
    case 'loop':
      return [ok('body', '循环体'), ok('done', '完成')];
    case 'retry':
      return [ok('body', '重试体'), ok('done', '完成'), fail('failed', '失败')];
    case 'switch': {
      const cases = Array.isArray(data.cases) ? (data.cases as string[]) : [];
      return [...cases.map((name) => ok(`case:${name}`, name || '(未选目标)')), ok('default', '其他')];
    }
    default:
      return [ok('next', '下一步')];
  }
}

interface ConditionLike {
  kind?: string;
  targets?: string[];
  target?: string;
  name?: string;
  op?: string;
  value?: unknown;
  cond?: ConditionLike;
  conds?: ConditionLike[];
}

export function targetRefs(type: string, data: Record<string, unknown> = {}): string[] {
  const str = (v: unknown) => (typeof v === 'string' && v ? [v] : []);
  const list = (v: unknown) => (Array.isArray(v) ? (v as string[]).filter(Boolean) : []);
  switch (type) {
    case 'tap':
    case 'longPress':
    case 'waitGone':
      return str(data.target);
    case 'swipe':
      return [...str(data.from), ...str(data.to)];
    case 'waitFor':
      return list(data.any);
    case 'switch':
      return list(data.cases);
    case 'if':
    case 'loop':
      return conditionTargets(data.when as ConditionLike | undefined);
    default:
      return [];
  }
}

function conditionTargets(cond: ConditionLike | undefined): string[] {
  if (!cond) return [];
  switch (cond.kind) {
    case 'visible':
      return cond.targets ?? [];
    case 'missing':
      return cond.target ? [cond.target] : [];
    case 'not':
      return conditionTargets(cond.cond);
    case 'all':
    case 'any':
      return (cond.conds ?? []).flatMap(conditionTargets);
    default:
      return [];
  }
}

function formatMsRange(minMs: number, maxMs: number): string {
  const fmt = (ms: number) => `${(ms / 1000).toFixed(ms % 1000 === 0 ? 0 : 1)}s`;
  if (minMs === maxMs) return fmt(minMs);
  return `${fmt(minMs)} ~ ${fmt(maxMs)}`;
}

function describeCondition(cond: ConditionLike | undefined): string {
  if (!cond || !cond.kind) return '(未设置)';
  switch (cond.kind) {
    case 'visible':
      return `可见: ${(cond.targets ?? []).join(' | ') || '未选'}`;
    case 'missing':
      return `不可见: ${cond.target || '未选'}`;
    case 'var':
      return `${cond.name || '?'} ${cond.op || '=='} ${String(cond.value ?? '')}`;
    case 'not':
      return `非(${describeCondition(cond.cond)})`;
    case 'all':
      return `全部(${(cond.conds ?? []).length})`;
    case 'any':
      return `任一(${(cond.conds ?? []).length})`;
    default:
      return cond.kind;
  }
}

export function summarizeNode(type: string, data: Record<string, unknown> = {}): string {
  switch (type) {
    case 'tap':
    case 'longPress':
      return String(data.target || '未选择目标');
    case 'swipe':
      return `${data.from || '起点'} → ${data.to || '按比例'}`;
    case 'key':
      return String(data.key ?? '');
    case 'text':
      return String(data.text ?? '');
    case 'log':
      return String(data.msg ?? '');
    case 'sleep':
      return formatMsRange(Number(data.minMs ?? 0), Number(data.maxMs ?? 0));
    case 'waitFor':
      return ((data.any as string[]) ?? []).join(' | ') || '未选择目标';
    case 'waitGone':
      return String(data.target || '未选择目标');
    case 'waitStable':
      return `稳定 ${data.ms ?? 0} ms`;
    case 'if':
      return describeCondition(data.when as ConditionLike | undefined);
    case 'switch':
      return `${((data.cases as string[]) ?? []).length} 个分支`;
    case 'loop': {
      const mode = data.mode as string;
      if (mode === 'forever') return '无限循环';
      if (mode === 'while') return `当 ${describeCondition(data.when as ConditionLike | undefined)}`;
      return `${data.count ?? 1} 次`;
    }
    case 'retry':
      return `最多 ${data.times ?? 3} 次`;
    case 'setVar':
      return `${data.name || '?'} = ${String(data.value ?? '')}`;
    case 'snapshot':
      return String(data.label ?? '');
    default:
      return '';
  }
}
