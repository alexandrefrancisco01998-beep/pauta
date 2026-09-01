
export { notificarNovoSeguidor } from "./functions/notificarNovoSeguidor";
export { buscarNotificacoesPendentes } from "./functions/buscarNotificacoesPendentes";
export { marcarNotificacoesLidas } from "./functions/marcarNotificacoesLidas";
export { buscarEscolaDoUsuario } from "./functions/buscarEscolaDoUsuario";
export { buscarDadosEscola } from "./functions/buscarDadosEscola";
export { criarEscola } from "./functions/criarEscola";
export { adicionarProfessor } from "./functions/adicionarProfessor";
export { removerProfessor } from "./functions/removerProfessor";
export { buscarProfessoresDaEscola } from "./functions/buscarProfessoresDaEscola";
export { vincularMembrosAuto } from "./functions/vincularMembrosAuto";
export { deletarSala } from "./functions/deletarSala";
export { sairDaSala } from "./functions/sairDaSala";
export { criarSala } from "./functions/criarSala";
export { lancarNotasIndividuais } from "./functions/backup/lancarNotasIndividuais";

export { restaurarBackupTurmas } from "./functions/restaurarBackupTurmas";
export { entrarNaSala } from "./functions/entrarNaSala";
export { gerarCaderneta } from "./functions/gerarCaderneta";
export { processDebitoPayment, checkDebitoPayStatus, debitoPayWebhook , verificarAcessoPro} from "./functions/debitoPay";
export { criarBackupTurma }      from "./functions/backup/criarBackupTurma";
export { consultarNotasPorCodigo } from "./functions/consulta/consultarNotasPorCodigo";
export { listarFilhosVinculados, removerVinculoFilho } from "./functions/consulta/vinculosFilhos";
export { enviarNotificacaoParaUsuario, enviarNotificacaoParaVarios } from "./functions/notificacoes/enviarPush";
export { registrarFcmToken } from "./functions/notificacoes/registrarFcmToken";
export { gerarMapaEstatisticoEscola }      from "./functions/backup/gerarMapaEstatisticoEscola";
export { gerarMapaAproveitamentoEscola }      from "./functions/backup/gerarMapaAproveitamentoEscola";

export {
  publishLessonSlot1,
  publishLessonSlot2,
  publishLessonSlot3,
  publishLessonSlot4,
  testPublishLessonNow,
  seedTopicBank,
  scheduledFacebookPost,
  publishNow,
} from "./functions/facebookbot";

export { extrairNomesFoto }      from "./functions/extrairNomesFoto";



