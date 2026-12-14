# Estilo "Recorte" — a cara de toda interface do UCDM

Vale para **toda tela, HUD, aviso e menu novo** do mod. Nasceu do `menu.kra` (arte do usuário): título com borda
branca recortada à mão que se redesenha, faixa vermelha inclinada, moldura branca, xadrez escuro, seta e runas.
Referência de atitude: menus do Persona 5 (inclinação, colagem, contraste) — tomada como inspiração, não copiada.

A regra de ouro: **parece feito à mão, com tesoura e caneta**, nunca um painel genérico.

## Cores (em `client/ui/UiKit`)

| Nome | Hex | Uso |
|---|---|---|
| INK | `0B070E` | sombra dura e contornos |
| PLUM / PLUM_LIGHT | `1E1526` / `362546` | miolo de painéis e botões |
| PAPER | `FFFFFF` | recortes e linhas |
| GOLD | `FFD66A` | o que está escolhido, números que sobem |
| RED / RED_DARK | `EE2D2A` / `7D0000` | faixas de título e ação principal |
| RUNE | `C184FF` | magia, runas, detalhe secundário |
| MUTED | `BDB1C6` | rótulos |

Cada opção (classe, raça, habilidade...) tem **uma cor própria**, usada na lingueta e no emblema.

## Peças (usar as do `UiKit`; criar novas lá, não soltas na tela)

- `panel` — recorte branco irregular + miolo escuro + sombra preta deslocada para baixo e à direita.
- `ribbon` — título: faixa vermelha inclinada com degrau escuro e brilho fino.
- `strip` — botão/opção: paralelogramo que desliza para a direita ao passar o mouse, com lingueta colorida.
- `ragged` / `polygon` — formas livres (emblemas, balões). Desenhadas como malha única: nunca em tiras.
- `title` — texto em relevo (o mesmo do menu). `paragraph` — texto corrido em escala **inteira**.
- Seta do usuário (`MenuArt.ARROW`) para o item escolhido; runas `sga_*` para magia e partículas.
- Fundo: `MenuTheme.checker` + `MenuTheme.frame` em telas cheias.

## Movimento (tudo se mexe um pouco)

- Contornos recortados trocam de desenho **a cada 1 segundo** (3 quadros), sem pulo de escala.
- Entrada: peças chegam de fora, uma depois da outra (0,05 s), passando do ponto e voltando (`easeOutBack`).
- Parado: balanço leve em ícones, seta indo e vindo, anel de runas girando.
- Escolha: o emblema dá um solavanco e gira; gráficos interpolam até o novo valor.
- Confirmação importante: explosão de runas + clarão + fecha em preto.
- Entre telas: fade preto (`MenuTransition`).

## Som

Passar o mouse: clique baixo e agudo. Escolher: tom que sobe conforme a posição + sino. Trocar de passo: página.
Confirmar algo grande: fanfarra + encantamento. (Provisórios, do próprio Minecraft.)

## Composição

- Medidas em 3840x2160 via `MenuLayout`; desenhar em pixels reais; testar 1600x900 e 1280x720.
- Assimetria e inclinação: nada de grade centralizada perfeita nem cartões iguais lado a lado.
- Uma ideia forte por tela (um emblema grande, um número grande), o resto pequeno.
- Sombra é sempre um bloco preto deslocado.

## Não fazer

Cantos arredondados, degradê suave como fundo de painel, vidro fosco, brilho neon genérico, emoji, ícones de
biblioteca, texto pequeno cinza sobre cinza, caixas retas empilhadas com o mesmo espaçamento.

## Feedback de ações (padrão obrigatório)

Toda mecânica nova entrega, junto: som (vanilla em camadas, com tom variado), partículas (do jogo e as próprias
`spark`, `shard`, `wisp`, `rune`), efeito com shader (`Fx` no servidor, desenho em `client/vfx`, pixelado) e, quando o
corpo se mexe, animação por quadros-chave com antecipação, impacto, sobra e assentamento. Tremor de câmera só em
impacto forte e sempre respeitando a opção "Efeitos de tela".

## HUD (0.12.0)

- Cada peça do HUD é um `Piece` (em `client/hud`), desenhada no próprio espaço em unidades; o jogador move, gira e
  redimensiona. Peça nova = entrada no `Piece`, nome em `hud.ucdmrpg.piece.<id>` e desenho no `RpgHud`.
- Volume: sombra de contato atrás, friso iluminado em cima, miolo escuro, barras com luz quente em cima e sombra roxa
  embaixo (`HudStyle`). Texto sempre com contorno preto e escala em pixels inteiros.
- Texto da interface do mod sempre na fonte Small Caps (`ui/Caps`; arte em `tools/menu/make_font.py`).
- Armadura e fome ficam acima da hotbar, como o jogador está acostumado.
