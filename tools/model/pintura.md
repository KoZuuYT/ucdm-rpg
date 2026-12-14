# Pintura (receita aprovada)

Implementação de referência: `wildwonder-template-1.21.1/tools/clockwarden/paint.py`; paletas e tato em
`scripts/materials.py`.

Cada texel tem posição e normal no mundo. Um valor de luz contínuo (escala 0..7) vira um tom da paleta:

| Termo | Valor |
|---|---|
| base do material | ferro 2.95, ouro 3.5, bronze 4.5, couro 2.9, tecido 3.0, aço 4.1 |
| luz principal (0.45, 0.72, -0.52) | n·L x 1.25 (0.8 em tecido e couro) |
| degradê do elemento | (altura relativa - 0.5) x 1.5 |
| AO (40 raios contra voxels, até 7 unidades) | -(min(1, ao x 1.25)^0.9) x 4.0 (2.7 no gibão) |
| quinas, 1º e 2º pixel | topo +1.8/+0.65, lado +0.75/+0.2, baixo -1.5/-0.6 |
| brilho especular | duas faixas diagonais no elemento (metais) |
| tato do material | `materials.detail`: formas de 2 a 4 pixels |

Regras:

- **Paleta**: 8 tons por material; sombra gira para vinho/roxo e luz para âmbar. No **ferro, aço e gibão** a sombra
  fica neutra, levemente quente (o usuário não quer metal azulado): B <= R em todos os tons.
- Tons cheios em tudo; meio-tom só no tecido, para as dobras. Piso de 1 tom: nada de preto chapado.
- Limpeza de pixel solto depois de pintar, protegendo rebites e desenhos.
- Peça focal (elmo, rosto): mais clara e com chapas limpas (tato x 0,3).
- Rebite: 1 pixel claro com 1 escuro embaixo. Traço: pelo menos 1 pixel inteiro, contínuo.
- Fenda/visor: exagerar a inclinação para os degraus lerem.
- Da sheet vem **onde** há ferrugem ou detalhe, nunca a cor crua do pixel.
- Atlas: ladrilhos deduplicados com 1 texel de borda repetida; glowmask no mesmo layout.
- Fogo: faixa animada própria (22x56, 8 quadros, 6 tons), `.mcmeta` com width/height do quadro.
- Z-fighting: `zfight.resolve` afasta a face de cima 0,11 unidade sem mexer na UV. Incluir o fogo na checagem.

## Transições de cor (aprendido com as edições do usuário no Espírito Amaldiçoado)

O usuário aprovou a repintura por material e depois a refinou à mão. O que ele mudou vira regra:

- **Rampa fina**: 7 tons-chave + um meio-tom entre cada par (`scripts/color.py: fine_ramp`). Degrau inteiro só em
  quina ou fenda; em superfície, vizinhos diferem de meio tom. Um antebraço dele passou de 6 para 25 cores.
- **Nada de bloco chapado** em face grande (8x8 ou mais): manchas largas e orgânicas de baixo contraste, com a
  fronteira ondulada por ruído de baixa frequência (`color.tone(rampa, v, wobble)`), sem chuvisco e sem faixas retas.
- **Meios-tons ~meio degrau mais escuros** que o meu primeiro passe (roxo #501d80 -> #3d1768, #702a9b -> #582284).
- **Matiz**: sombra esfria e satura (ferro h220 -> h229); luz esquenta, clareia e perde saturação (limão
  h84 s72 -> h78 s57; roxo claro puxa para o magenta).
- **Metal** com desgaste (manchas claras e escuras), degradê ao longo da peça e brilho em rampa no alto, nunca um
  ponto branco solto nem xadrez de cavidade preta com quina branca.
- **Elos de corrente**: base clara o bastante para separar do corpo, degradê de cima para baixo em cada elo,
  sombra de contato onde um elo apoia no outro, cavidade um degrau abaixo (não preta). Exemplo:
  `tools/cursedspirit/chains.py`.
- **Luz rebatida** (`color.bounce`): a cor do corpo nas sombras do metal e um toque da energia perto da fonte.
  Discreta (0,2 a 0,3): forte demais suja o material e some com o contraste.
- **Peça focal** (rosto, máscara): pintada texel a texel num mapa de tons à mão; regra procedural embola.

Receita completa por material (rampas, oclusão por voxel, sombra de contato, fendas com borda escura e miolo aceso,
medidas no mundo para não dar emenda): `tools/cursedspirit/paint.py`.

- **Fogo no modelo**: o fogo ilumina o que está perto e virado para ele (`color.bounce` laranja). Amarelo puro vira
  mostarda sob o sombreado do Blockbench: o topo da rampa de lava puxa para o laranja (#ffbe38).
- **Nuvens de partículas em cubos** (labaredas, fumaça, fagulhas soltas): no Espírito Errante o usuário apagou todas.
  Perguntar se quer como partícula no jogo antes de modelar em cubos.
