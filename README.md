# Naruto Ninja Wars (Forge 1.20.1)

Addon independente para Narutoto 0.4.1 (não modifica o mod original).

## Compilar
Suba esta pasta para o GitHub (inclua a pasta `.github`); o workflow gera o `.jar` em Actions > Artifacts. Local: JDK 17 + Gradle 8.1.1 (`gradle build`).

## Vilas automáticas
Ao iniciar o mundo o addon só calcula 5 coordenadas num anel de 450 blocos ao redor do spawn (nenhum chunk é carregado).
Quando um jogador chega a menos de 96 blocos de uma vila, ela é construída em etapas (1 por segundo): quartel-general com Quadro de Missões, 4 portões e 8 casas.
Casas: estruturas do próprio Narutoto (Konoha, Suna e Kumo); Kiri e Iwa usam casas geradas. Terreno ruim (água/desnível) é evitado.
`/nw setvillage <vila>` ainda existe para escolher o local manualmente.

## Personagens
- Genin, Chunin, Jonin e ANBU de cada vila são os personagens do próprio Narutoto (ex.: konoha_genin, suna_jonin, konoha_anbu); o addon injeta a IA de guerra neles.
- Kages: Konoha = Tsunade (do mod), Suna = Gaara (do mod). Kiri (Mei Terumi), Kumo (A) e Iwa (Onoki) são Kages fortes criados pelo addon (400 de vida).
- Estudantes e fallback (sem o Narutoto) usam o ninja do addon.

## Quadro de Missões
Se o Quadro de Missões do quartel-general for destruído, a vila para de gerar ninjas (guarnição, Kage e reforços de guerra). Colocar um quadro novo na mesma posição restaura a vila.

## Amizade
Atacar qualquer ninja de uma vila faz você perder a amizade com ela por 20 min (matar: 1 hora): ninjas daquela vila te atacam. Em guerra, ninjas de vilas inimigas da sua já te atacam.

## Comandos
Jogadores: `/nw villages|status|join <vila>|leave|mission abandon`.
Admin: `/nw setvillage`, `/nw spawn <vila> <rank> [qtd]`, `/nw war start|stop|list`, `/nw relation <a> <b> <valor>`.
