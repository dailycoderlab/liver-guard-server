import { memo, useMemo } from 'react';
import {
  Background,
  Controls,
  Handle,
  Position,
  ReactFlow,
  type Edge,
  type Node,
  type NodeProps,
} from '@xyflow/react';
import type { AssetInfo, IrDoc, IrNode } from '@/api/types';
import { getNodeSpec, outputHandles, summarizeNode, targetRefs } from '@/ir/catalog';

interface PreviewNodeData extends Record<string, unknown> {
  kind: string;
  label?: string;
  params: Record<string, unknown>;
  thumbs: Array<{ name: string; url: string }>;
}

type PreviewFlowNode = Node<PreviewNodeData, 'lgPreview'>;

const PreviewNode = memo(function PreviewNode({ data }: NodeProps<PreviewFlowNode>) {
  const spec = getNodeSpec(data.kind);
  const Icon = spec.icon;
  const handles = outputHandles(data.kind, data.params);
  const summary = summarizeNode(data.kind, data.params);

  return (
    <div
      className="w-[220px] rounded-xl border border-[var(--line)] bg-[var(--card)] text-[var(--ink)]"
      style={{ boxShadow: 'var(--shadow-sm)' }}
    >
      <div className="relative flex h-8 items-center gap-1.5 rounded-t-[11px] px-2.5 text-[12px]">
        {data.kind !== 'start' && handles.length === 0 && (
          <Handle type="target" position={Position.Left} className="lg-handle-in" />
        )}
        <Icon className="h-3.5 w-3.5 shrink-0 text-[var(--ink2)]" />
        <span className="truncate font-medium text-[var(--ink)]">{data.label || spec.label}</span>
        {data.label && <span className="ml-auto shrink-0 text-[10px] text-[var(--ink3)]">{spec.label}</span>}
      </div>

      {(data.thumbs.length > 0 || summary) && (
        <div className="flex h-11 items-center gap-1.5 border-t border-[var(--line)]/60 px-2.5">
          {data.thumbs.map((thumb) => (
            <img
              key={thumb.name}
              src={thumb.url}
              alt={thumb.name}
              title={thumb.name}
              className="h-7 w-7 shrink-0 rounded-md border border-[var(--line)] bg-[var(--bg2)] object-contain"
            />
          ))}
          <span className="min-w-0 flex-1 truncate text-[11px] text-[var(--ink2)]">{summary}</span>
        </div>
      )}

      {handles.map((h, i) => (
        <div
          key={h.id}
          className="relative flex h-6 items-center justify-end border-t border-[var(--line)]/70 pr-3.5 pl-2.5 text-[11px]"
        >
          {i === 0 && data.kind !== 'start' && (
            <Handle type="target" position={Position.Left} className="lg-handle-in" />
          )}
          <span style={{ color: h.tone === 'fail' ? 'var(--danger)' : 'var(--ink2)' }}>
            {h.label}
          </span>
          <Handle
            type="source"
            position={Position.Right}
            id={h.id}
            className={h.tone === 'fail' ? 'lg-handle-fail' : 'lg-handle-ok'}
          />
        </div>
      ))}
    </div>
  );
});

const nodeTypes = { lgPreview: PreviewNode };

function resolvePos(node: IrNode, index: number): { x: number; y: number } {
  if (Array.isArray(node.pos) && node.pos.length >= 2) {
    return { x: Number(node.pos[0]) || 0, y: Number(node.pos[1]) || 0 };
  }
  if (node.pos && typeof node.pos === 'object' && 'x' in node.pos && 'y' in node.pos) {
    return { x: Number(node.pos.x) || 0, y: Number(node.pos.y) || 0 };
  }
  return { x: (index % 4) * 280, y: Math.floor(index / 4) * 160 };
}

interface FlowPreviewProps {
  ir: IrDoc | null;
  assets: AssetInfo[];
}

export function FlowPreview({ ir, assets }: FlowPreviewProps) {
  const { nodes, edges } = useMemo(() => {
    const assetBySha = new Map(assets.map((a) => [a.sha256, a.url]));
    const targets = ir?.targets ?? {};
    const rawNodes = ir?.flow?.nodes ?? [];
    const rawEdges = ir?.flow?.edges ?? [];

    const builtNodes: PreviewFlowNode[] = rawNodes.map((n, idx) => {
      const params = (n.data && typeof n.data === 'object' ? n.data : {}) as Record<string, unknown>;
      const refs = [...new Set(targetRefs(n.type, params))].slice(0, 3);
      const thumbs: Array<{ name: string; url: string }> = [];
      for (const refName of refs) {
        const target = targets[refName];
        if (target?.asset) {
          const url = assetBySha.get(target.asset);
          if (url) {
            thumbs.push({ name: refName, url });
          }
        }
      }
      return {
        id: n.id,
        type: 'lgPreview',
        position: resolvePos(n, idx),
        draggable: false,
        selectable: false,
        connectable: false,
        data: {
          kind: n.type,
          label: n.label,
          params,
          thumbs,
        },
      };
    });

    const builtEdges: Edge[] = rawEdges.map((e) => {
      const isFail =
        e.sourceHandle === 'fail' ||
        e.sourceHandle === 'timeout' ||
        e.sourceHandle === 'failed' ||
        e.sourceHandle === 'false';
      return {
        id: e.id,
        source: e.source,
        sourceHandle: e.sourceHandle,
        target: e.target,
        type: 'smoothstep',
        animated: false,
        style: {
          stroke: isFail ? 'var(--danger)' : 'var(--ink3)',
          strokeWidth: 1.6,
          opacity: isFail ? 0.85 : 0.75,
        },
      };
    });

    return { nodes: builtNodes, edges: builtEdges };
  }, [ir, assets]);

  if (nodes.length === 0) {
    return (
      <div className="flex h-64 items-center justify-center rounded-2xl border border-[var(--line)] bg-[var(--bg2)] text-sm text-[var(--ink3)]">
        暂无可预览的流程图节点
      </div>
    );
  }

  return (
    <div className="h-[460px] w-full overflow-hidden rounded-2xl border border-[var(--line)] bg-[var(--bg2)]">
      <ReactFlow
        nodes={nodes}
        edges={edges}
        nodeTypes={nodeTypes}
        fitView
        fitViewOptions={{ padding: 0.2 }}
        minZoom={0.2}
        maxZoom={1.5}
        nodesDraggable={false}
        nodesConnectable={false}
        elementsSelectable={false}
        proOptions={{ hideAttribution: true }}
      >
        <Background color="var(--line)" gap={22} size={1.2} />
        <Controls showInteractive={false} className="lg-flow-controls" />
      </ReactFlow>
    </div>
  );
}
