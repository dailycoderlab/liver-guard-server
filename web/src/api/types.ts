export interface UserProfile {
  id: string;
  username: string;
  displayName: string;
  avatarUrl: string;
  email: string;
}

export interface AssetInfo {
  sha256: string;
  sizeBytes: number;
  width: number;
  height: number;
  url: string;
}

export interface IrNode {
  id: string;
  type: string;
  pos?: { x: number; y: number } | [number, number];
  label?: string;
  maxVisits?: number;
  data?: Record<string, unknown>;
}

export interface IrEdge {
  id: string;
  source: string;
  sourceHandle?: string;
  target: string;
}

export interface IrTarget {
  kind?: string;
  asset?: string;
  threshold?: number;
  strategy?: string;
  point?: [number, number];
  [key: string]: unknown;
}

export interface IrDoc {
  version?: number;
  name?: string;
  targets?: Record<string, IrTarget>;
  flow?: {
    nodes?: IrNode[];
    edges?: IrEdge[];
  };
}

export interface ShareDetailResponse {
  code: string;
  title: string;
  description: string | null;
  tags: string[];
  irVersion: number;
  nodeCount: number;
  targetCount: number;
  osHint: string | null;
  resolutionHint: string | null;
  downloadCount: number;
  createdAt: string;
  expiresAt: string | null;
  ir: IrDoc | null;
  assets: AssetInfo[];
}

export interface MyShareItem {
  code: string;
  title: string;
  description: string | null;
  tags: string[];
  irVersion: number;
  nodeCount: number;
  targetCount: number;
  downloadCount: number;
  shareUrl: string;
  deepLink: string;
  createdAt: string;
  expiresAt: string | null;
  expired: boolean;
}

export interface HubScriptSummary {
  id: string;
  authorId: string;
  authorName: string;
  authorAvatar: string | null;
  title: string;
  description: string | null;
  tags: string[];
  version: number;
  changelog: string | null;
  irVersion: number;
  nodeCount: number;
  targetCount: number;
  resolutionHint: string | null;
  downloadCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface HubScriptListResponse {
  items: HubScriptSummary[];
  total: number;
  page: number;
  pageSize: number;
  tags: string[];
}

export interface HubScriptDetailResponse extends HubScriptSummary {
  ir: IrDoc | null;
  assets: AssetInfo[];
}

export interface ApiErrorBody {
  code?: string;
  message?: string;
}
