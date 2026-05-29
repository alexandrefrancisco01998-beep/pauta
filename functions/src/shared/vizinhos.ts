import { MatchResult } from "./types";

// ─────────────────────────────────────────────────────────────────
//  MAPA DE VIZINHOS — Moçambique completo
// ─────────────────────────────────────────────────────────────────

export const vizinhos: Record<string, string[]> = {
    "Ancuabe": ["Chiúre","Montepuez","Balama","Pemba"],
    "Balama": ["Montepuez","Namuno","Ancuabe","Chiúre"],
    "Chiúre": ["Ancuabe","Pemba","Mecúfi","Montepuez","Namuno"],
    "Ibo": ["Quissanga","Mecúfi"],
    "Macomia": ["Quissanga","Meluco","Muidumbe","Nangade"],
    "Mecúfi": ["Pemba","Chiúre","Mossuril","Ibo","Quissanga"],
    "Meluco": ["Macomia","Muidumbe","Nangade","Mecula"],
    "Metuge": ["Pemba","Chiúre","Montepuez","Namuno"],
    "Mocímboa da Praia": ["Muidumbe","Nangade","Palma"],
    "Montepuez": ["Balama","Namuno","Chiúre","Ancuabe","Metuge","Mueda"],
    "Mueda": ["Muidumbe","Montepuez","Namuno","Nangade"],
    "Muidumbe": ["Mueda","Mocímboa da Praia","Nangade","Macomia","Meluco"],
    "Namuno": ["Montepuez","Balama","Chiúre","Metuge","Mueda"],
    "Nangade": ["Muidumbe","Mocímboa da Praia","Palma","Macomia","Meluco"],
    "Palma": ["Mocímboa da Praia","Nangade"],
    "Pemba": ["Metuge","Chiúre","Mecúfi","Ancuabe"],
    "Quissanga": ["Mecúfi","Macomia","Ibo"],
    "Chimbonila": ["Lichinga","Mandimba","Mecanhelas","Lago"],
    "Cuamba": ["Mandimba","Mecanhelas","Malema","Ribaué","Maúa","Metarica"],
    "Lago": ["Chimbonila","Lichinga","Mecula","Mavago"],
    "Lichinga": ["Chimbonila","Mandimba","Sanga","Lago","Muembe"],
    "Majune": ["Maúa","Muembe","Nipepe","Marrupa"],
    "Mandimba": ["Chimbonila","Lichinga","Cuamba","Mecanhelas"],
    "Marrupa": ["Muembe","Majune","Nipepe","Mecula","Mavago"],
    "Maúa": ["Cuamba","Majune","Muembe","Metarica","Nipepe"],
    "Mavago": ["Lago","Mecula","Marrupa"],
    "Mecanhelas": ["Cuamba","Mandimba","Chimbonila","Malema"],
    "Mecula": ["Mavago","Lago","Marrupa","Meluco"],
    "Metarica": ["Cuamba","Maúa","Nipepe","Malema"],
    "Muembe": ["Lichinga","Majune","Maúa","Marrupa","Sanga"],
    "N'gauma": ["Sanga","Lichinga","Muembe"],
    "Nipepe": ["Majune","Maúa","Metarica","Marrupa"],
    "Sanga": ["Lichinga","Muembe","N'gauma"],
    "Angoche": ["Moma","Larde","Mogincual","Mogovolas"],
    "Eráti": ["Monapo","Meconta","Memba","Muecate","Nacala-a-Velha"],
    "Ilha de Moçambique": ["Mossuril","Mecubúri","Nacala Porto"],
    "Lalaua": ["Malema","Murrupula","Ribaué","Mecubúri"],
    "Larde": ["Angoche","Moma","Mogincual"],
    "Liúpo": ["Malema","Mecubúri","Murrupula","Ribaué"],
    "Malema": ["Cuamba","Mecanhelas","Lalaua","Liúpo","Ribaué","Metarica"],
    "Meconta": ["Monapo","Eráti","Muecate","Mecubúri","Nacala Porto"],
    "Mecubúri": ["Meconta","Muecate","Murrupula","Lalaua","Liúpo","Ilha de Moçambique"],
    "Memba": ["Eráti","Nacala-a-Velha","Nacala Porto","Mossuril"],
    "Mogincual": ["Angoche","Larde","Moma","Mogovolas"],
    "Mogovolas": ["Angoche","Mogincual","Moma","Murrupula","Nampula"],
    "Moma": ["Angoche","Larde","Mogincual","Mogovolas"],
    "Monapo": ["Eráti","Meconta","Muecate","Nacala-a-Velha","Mossuril"],
    "Mossuril": ["Memba","Monapo","Nacala Porto","Ilha de Moçambique"],
    "Muecate": ["Meconta","Monapo","Eráti","Mecubúri","Murrupula"],
    "Murrupula": ["Mecubúri","Muecate","Mogovolas","Lalaua","Liúpo","Nampula"],
    "Nacala-a-Velha": ["Eráti","Monapo","Memba","Nacala Porto"],
    "Nacala Porto": ["Nacala-a-Velha","Meconta","Memba","Mossuril","Ilha de Moçambique"],
    "Nacarôa": ["Eráti","Monapo","Ribaué"],
    "Nampula": ["Murrupula","Mogovolas","Rapale","Ribaué","Mecubúri"],
    "Rapale": ["Nampula","Ribaué","Mogovolas"],
    "Ribaué": ["Lalaua","Liúpo","Malema","Cuamba","Nampula","Rapale","Nacarôa"],
    "Alto Molócuè": ["Gurué","Ile","Namarrói","Lugela","Mocuba"],
    "Chinde": ["Mopeia","Morrumbala","Inhassunge"],
    "Gilé": ["Pebane","Mocuba","Alto Molócuè","Namarrói","Lugela"],
    "Gurué": ["Ile","Alto Molócuè","Namarrói","Morrumbala","Milange"],
    "Ile": ["Gurué","Alto Molócuè","Lugela","Milange"],
    "Inhassunge": ["Quelimane","Chinde","Nicoadala"],
    "Lugela": ["Ile","Alto Molócuè","Gilé","Mocuba","Milange"],
    "Maganja da Costa": ["Pebane","Moma","Nicoadala","Mocuba"],
    "Milange": ["Gurué","Ile","Lugela","Morrumbala"],
    "Mocuba": ["Alto Molócuè","Lugela","Gilé","Pebane","Maganja da Costa","Nicoadala"],
    "Mopeia": ["Morrumbala","Chinde","Nicoadala","Quelimane"],
    "Morrumbala": ["Gurué","Milange","Mopeia","Chinde"],
    "Namarrói": ["Gurué","Alto Molócuè","Gilé"],
    "Nicoadala": ["Quelimane","Inhassunge","Mocuba","Maganja da Costa","Mopeia"],
    "Pebane": ["Maganja da Costa","Mocuba","Gilé","Moma"],
    "Quelimane": ["Nicoadala","Inhassunge","Mopeia"],
    "Angónia": ["Tsangano","Macanga","Chiuta"],
    "Cahora-Bassa": ["Zumbo","Marávia","Chifunde","Magóe","Changara"],
    "Changara": ["Cahora-Bassa","Magóe","Marara","Mutarara","Tete","Moatize"],
    "Chifunde": ["Cahora-Bassa","Marávia","Zumbo"],
    "Chiuta": ["Angónia","Tsangano","Macanga"],
    "Dôa": ["Mutarara","Marara","Changara"],
    "Macanga": ["Angónia","Chiuta","Tsangano","Marávia"],
    "Magóe": ["Cahora-Bassa","Changara","Marara"],
    "Marara": ["Changara","Magóe","Dôa","Mutarara"],
    "Marávia": ["Cahora-Bassa","Chifunde","Zumbo","Macanga"],
    "Moatize": ["Tete","Changara","Tsangano","Mutarara"],
    "Mutarara": ["Changara","Marara","Dôa","Moatize"],
    "Tete": ["Moatize","Changara","Mutarara"],
    "Tsangano": ["Angónia","Macanga","Chiuta","Moatize"],
    "Zumbo": ["Cahora-Bassa","Chifunde","Marávia"],
    "Báruè": ["Manica","Gondola","Tambara","Macossa"],
    "Chimoio": ["Gondola","Sussundenga","Manica"],
    "Gondola": ["Chimoio","Báruè","Manica","Nhamatanda"],
    "Guro": ["Tambara","Macossa","Chibabava"],
    "Macossa": ["Báruè","Tambara","Guro","Cheringoma"],
    "Manica": ["Chimoio","Gondola","Báruè","Sussundenga"],
    "Mossurize": ["Sussundenga","Chibabava"],
    "Muanza": ["Cheringoma","Caia","Nhamatanda"],
    "Sussundenga": ["Chimoio","Manica","Mossurize","Gondola"],
    "Tambara": ["Báruè","Guro","Macossa"],
    "Beira": ["Dondo","Nhamatanda","Búzi"],
    "Búzi": ["Beira","Nhamatanda","Chibabava","Machanga"],
    "Caia": ["Cheringoma","Muanza","Marromeu","Chemba"],
    "Chemba": ["Caia","Marromeu","Cheringoma","Maringué"],
    "Cheringoma": ["Muanza","Caia","Macossa","Chemba","Marromeu"],
    "Chibabava": ["Búzi","Machanga","Guro","Mossurize"],
    "Dondo": ["Beira","Nhamatanda","Gorongosa"],
    "Gorongosa": ["Dondo","Nhamatanda","Maringué","Cheringoma"],
    "Machanga": ["Búzi","Chibabava","Marromeu"],
    "Maringué": ["Chemba","Gorongosa","Cheringoma"],
    "Marromeu": ["Caia","Chemba","Machanga","Cheringoma"],
    "Nhamatanda": ["Beira","Dondo","Búzi","Gondola","Gorongosa"],
    "Funhalouro": ["Mabote","Panda","Govuro","Massinga"],
    "Govuro": ["Funhalouro","Massinga","Vilankulo"],
    "Homoíne": ["Jangamo","Inharrime","Massinga","Panda"],
    "Inharrime": ["Homoíne","Jangamo","Zavala","Inhambane"],
    "Inhambane": ["Inharrime","Jangamo","Massinga","Vilankulo"],
    "Jangamo": ["Homoíne","Inharrime","Inhambane"],
    "Mabote": ["Funhalouro","Panda","Vilankulo","Govuro"],
    "Massinga": ["Funhalouro","Govuro","Homoíne","Panda","Inhambane"],
    "Maxixe": ["Inhambane","Zavala"],
    "Panda": ["Funhalouro","Homoíne","Mabote","Massinga"],
    "Vilankulo": ["Govuro","Inhambane","Mabote"],
    "Zavala": ["Inharrime","Maxixe"],
    "Bilene Macia": ["Chókwè","Chibuto","Manjacaze","Magude"],
    "Chibuto": ["Chókwè","Bilene Macia","Manjacaze","Massingir","Chicualacuala"],
    "Chicualacuala": ["Massingir","Chibuto","Mabalane"],
    "Chigubo": ["Mabalane","Chicualacuala","Massangena"],
    "Chókwè": ["Bilene Macia","Chibuto","Guijá","Xai-Xai"],
    "Guijá": ["Chókwè","Massingir","Chibuto"],
    "Mabalane": ["Chicualacuala","Chigubo","Massangena"],
    "Manjacaze": ["Bilene Macia","Chibuto","Xai-Xai"],
    "Massingir": ["Chibuto","Chicualacuala","Guijá","Magude"],
    "Massangena": ["Chigubo","Mabalane"],
    "Xai-Xai": ["Chókwè","Manjacaze","Bilene Macia"],
    "Boane": ["Matola","Moamba","Namaacha","Matutuíne"],
    "Magude": ["Moamba","Manhiça","Massingir","Bilene Macia"],
    "Manhiça": ["Marracuene","Moamba","Magude","Xai-Xai"],
    "Marracuene": ["Manhiça","Moamba","Maputo Cidade"],
    "Matola": ["Boane","Moamba","Marracuene","Maputo Cidade"],
    "Matutuíne": ["Boane","Namaacha"],
    "Moamba": ["Boane","Manhiça","Marracuene","Matola","Namaacha","Magude"],
    "Namaacha": ["Boane","Moamba","Matutuíne"],
    "Maputo Cidade": ["Matola","Marracuene","Boane"],
};

export function getVizinhos(d: string): string[] { return vizinhos[d] ?? []; }

// ─────────────────────────────────────────────────────────────────
//  MOTOR DE PROBABILIDADE DE MATCH
// ─────────────────────────────────────────────────────────────────

export function calcularProbabilidade(
    novoPedido: Record<string, any>,
    outroPedido: Record<string, any>
): MatchResult | null {

    const meuDistrito    = novoPedido.currentDistrict as string;
    const meuDestino     = (novoPedido.desiredDistricts as string[])?.[0];
    const outroDistrito  = outroPedido.currentDistrict as string;
    const outroDestino   = (outroPedido.desiredDistricts as string[])?.[0];
    const outroNome      = outroPedido.nomeUsuario ?? "Um professor";

    if (!meuDistrito || !meuDestino || !outroDistrito || !outroDestino) return null;

    const vizMeuDistrito  = getVizinhos(meuDistrito);
    const vizMeuDestino   = getVizinhos(meuDestino);
    const vizOutroDistrito= getVizinhos(outroDistrito);
    const vizOutroDestino = getVizinhos(outroDestino);

    // Condição A: outro está exatamente onde eu quero ir
    const outroEstaOndeEuQuero = outroDistrito === meuDestino;
    // Condição B: outro quer ir exatamente para onde eu estou
    const outroQuerOndeEstou   = outroDestino === meuDistrito;
    // Condição C: outro está em vizinho do meu destino
    const outroEstaVizinhoDoMeuDestino = vizMeuDestino.includes(outroDistrito);
    // Condição D: outro quer ir para vizinho de onde eu estou
    const outroQuerVizinhoDoMeuDistrito= vizMeuDistrito.includes(outroDestino);
    // Condição E: eu estou em vizinho do destino do outro
    const euEstouVizinhoDoDestinoDoOutro = vizOutroDestino.includes(meuDistrito);
    // Condição F: eu quero ir para vizinho de onde o outro está
    const euQueroVizinhoDoOutro = vizOutroDistrito.includes(meuDestino);

    let score = 0;
    let razao = "";
    let tipo: MatchResult["tipo"] = "fraco";

    if (outroEstaOndeEuQuero && outroQuerOndeEstou) {
        score = 100;
        tipo  = "perfeito";
        razao = `${outroNome} está em ${outroDistrito} e quer ir para ${meuDistrito} — troca directa possível!`;
    } else if (outroEstaOndeEuQuero && outroQuerVizinhoDoMeuDistrito) {
        score = 88;
        tipo  = "quase_perfeito";
        razao = `${outroNome} está em ${outroDistrito} (onde queres ir) e quer ir para ${outroDestino}, vizinho de ${meuDistrito}`;
    } else if (outroEstaVizinhoDoMeuDestino && outroQuerOndeEstou) {
        score = 82;
        tipo  = "quase_perfeito";
        razao = `${outroNome} está em ${outroDistrito} (vizinho de ${meuDestino}) e quer ir para ${meuDistrito}`;
    } else if (outroEstaOndeEuQuero && euEstouVizinhoDoDestinoDoOutro) {
        score = 78;
        tipo  = "bom";
        razao = `${outroNome} está em ${outroDistrito} (onde queres ir). Tu estás em ${meuDistrito}, vizinho de ${outroDestino}`;
    } else if (outroEstaVizinhoDoMeuDestino && outroQuerVizinhoDoMeuDistrito) {
        score = 70;
        tipo  = "bom";
        razao = `${outroNome} está em ${outroDistrito} (vizinho de ${meuDestino}) e quer ir para ${outroDestino} (vizinho de ${meuDistrito})`;
    } else if (outroEstaOndeEuQuero && euQueroVizinhoDoOutro) {
        score = 65;
        tipo  = "bom";
        razao = `${outroNome} está em ${outroDistrito} (onde queres ir). O teu destino ${meuDestino} é vizinho de ${outroDistrito}`;
    } else if (euEstouVizinhoDoDestinoDoOutro && outroQuerVizinhoDoMeuDistrito) {
        score = 55;
        tipo  = "possivel";
        razao = `${outroNome} está em ${outroDistrito} e quer ${outroDestino}. Existe proximidade geográfica com a tua situação`;
    } else if (outroEstaVizinhoDoMeuDestino && euEstouVizinhoDoDestinoDoOutro) {
        score = 50;
        tipo  = "possivel";
        razao = `${outroNome} está perto de ${meuDestino} e tu estás perto de ${outroDestino} — vale a pena conversar`;
    } else if (euQueroVizinhoDoOutro && outroQuerVizinhoDoMeuDistrito) {
        score = 45;
        tipo  = "possivel";
        razao = `Os vossos distritos estão na mesma zona geográfica — permuta aproximada possível`;
    } else if (outroEstaVizinhoDoMeuDestino || outroQuerOndeEstou || euEstouVizinhoDoDestinoDoOutro) {
        score = 35;
        tipo  = "fraco";
        razao = `${outroNome} tem ligação geográfica parcial ao teu pedido`;
    } else {
        return null; // sem ligação — não notifica
    }

    const notificacao = montarNotificacao(tipo, outroNome, outroDistrito, meuDestino, meuDistrito, score);

    return { score, tipo, razao, ...notificacao };
}

export function montarNotificacao(
    tipo: MatchResult["tipo"],
    outroNome: string,
    outroDistrito: string,
    meuDestino: string,
    meuDistrito: string,
    score: number
): { notificacaoTitulo: string; notificacaoBody: string } {

    switch (tipo) {
        case "perfeito":
            return {
                notificacaoTitulo: "🎯 Match Perfeito encontrado!",
                notificacaoBody:   `${outroNome} está em ${outroDistrito} e quer ir para ${meuDistrito}. Troca directa possível!`,
            };
        case "quase_perfeito":
            return {
                notificacaoTitulo: "🔥 Match muito provável! (${score}%)",
                notificacaoBody:   `${outroNome} em ${outroDistrito} pode ser o teu par de permuta. Entra em contacto!`,
            };
        case "bom":
            return {
                notificacaoTitulo: `✅ Boa probabilidade de permuta (${score}%)`,
                notificacaoBody:   `${outroNome} está próximo de ${meuDestino}. Vale a pena conversar sobre a permuta.`,
            };
        case "possivel":
            return {
                notificacaoTitulo: `💬 Permuta possível (${score}%)`,
                notificacaoBody:   `${outroNome} em ${outroDistrito} tem interesse numa zona próxima à tua. Pode haver solução!`,
            };
        default:
            return {
                notificacaoTitulo: `📍 Professor interessado na tua zona (${score}%)`,
                notificacaoBody:   `${outroNome} pode estar interessado na tua permuta. Verifica o perfil.`,
            };
    }
}
