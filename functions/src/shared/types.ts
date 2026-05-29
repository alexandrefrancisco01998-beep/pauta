import { CallableRequest } from "firebase-functions/v2/https";

export interface MembroSala {
  userId: string;
  nome: string;
  foto: string;
}

export interface SalaData {
  nome?: string;
  codigo?: string;
  descricao?: string;
  criadorId?: string;
  criadorNome?: string;
  criadorFoto?: string;
  categoria?: string;
  privacidade?: string;
  escolaId?: string;
  cor?: string;
  ativa?: boolean;
  totalMembros?: number;
  classe?: string | null;
  membros?: Record<string, MembroSala>;
}

export interface EscolaData {
  id?: string;
  nome?: string;
  pedagogicoId?: string;
  pedagogicoNome?: string;
  professoresIds?: string[];
  pedagogicosIds?: string[];
  membrosVinculadosIds?: string[];
  ultimaSincronizacao?: number;
  dataCriacao?: number;
}

export interface NotificacaoData {
  type: string;
  seguidorId: string;
  seguidorNome: string;
  seguidorFoto: string;
  lida: boolean;
  timestamp: FirebaseFirestore.FieldValue;
}

export interface MatchResult {
  score: number;
  tipo: "perfeito" | "quase_perfeito" | "bom" | "possivel" | "fraco";
  notificacaoTitulo: string;
  notificacaoBody: string;
  razao: string;
}
