# Proposta de polimento — UCDM RPG 0.21.0

> **Status (2026-12-15):** feito nas versões 0.21.1 a 0.26.0 — pacotes A, B, C, E, F, H e I. **Fora de propósito:** sons
> próprios (D, decisão do dono: sem sons gerados) e chefes/contratos (G, precisam ser planejados antes).

Análise do projeto inteiro (código, telas, HUD, combate, habilidades, textos), feita em 2026-12-15. Nada foi mudado:
isto é só a proposta. Cada item diz **o que vi**, **o que propor** e **quanto custa** (P = pequeno, M = médio, G = grande).

Base da análise: ~20 mil linhas de Java, 21 testes, 98 imagens de interface, 20 partículas, 0 sons próprios, e prints
novos do HUD, da luta, das habilidades, da clínica do Doc, da cena de criação e do menu.

## O que já está forte (manter)

- Combate com leitura clara: preparo, interrupção, postura, parry, esquiva e duelo configurável.
- Menu principal, criação de personagem e clínica do Doc: têm identidade própria (papel recortado, faixa vermelha).
- Textos de classes, arquétipos e origens têm voz ("Ou diz que leu. Funciona do mesmo jeito.").
- Fluxo de colaboração (GitHub, `/enviar`, `/juntar`) e testes automáticos.

## 1. Jogabilidade e mecânicas

**1.1 As classes não mudam o jogo (G).** Lutador, Atirador, Místico, Guardião e Engenheiro só dão porcentagens e
bônus pequenos (ex.: +10% de dano corpo a corpo). As habilidades vêm todas da raça, só 3 por raça, e os slots 4, 5 e 6
ficam vazios para quem não é ciber-humano. Proposta: cada classe ganha **2 habilidades próprias** nos slots 4 e 5, e
o arquétipo ganha **1 passiva ativa** no slot 6 (ex.: Herói = "último fôlego", Trapaceiro = "sumir atrás do alvo").
Isso multiplica as builds (7 raças × 5 classes) sem mexer nas raças.

**1.2 Não há contra o que lutar além do vanilla (G).** Os pontos vêm de causar/receber dano e matar, então o mundo é
o do Minecraft normal. Proposta em três camadas, cada uma usando o que já existe (preparo, postura, parry):
- **Elites:** monstros comuns que aparecem com um nome, uma habilidade preparada e postura própria.
- **Chefes de arena:** 2 ou 3 chefes com fases, em arenas pequenas geradas no mundo, que ensinam parry/esquiva.
- **Contratos:** missões curtas dadas pelo Doc ou por um quadro (matar elite, sobreviver a ondas, escoltar) que pagam
  pontos de treino e esmeraldas.

**1.3 Pontos de treino fáceis de farmar (P).** Hoje o ganho é proporcional à vida do alvo, sem teto: bater no boneco ou
em bichos pagos igual a monstros. Proposta: retorno que cai ao repetir o mesmo alvo, bônus por **estilo** (parry
perfeito, combo de 5, esquiva perfeita, tiro na cabeça), e o boneco de treino paga pouco depois do nível 5.

**1.4 Balanceamento só no palpite (M).** Os números de PvP e de raças são estimativas. O boneco já defende, ataca e
faz parry. Proposta: um **teste de torneio** automático que faz cada raça duelar contra cada outra (49 combinações) com
um piloto simples e gera uma tabela de vitórias. Quando alguma raça passar de ~60% ou cair de ~40%, o teste avisa.
Não substitui jogar, mas pega os erros grossos antes de você abrir o jogo.

**1.5 Combos e habilidades quase não conversam (M).** Há "emendar habilidade no golpe", mas nada recompensa o
encadeamento. Proposta: **medidor de ritmo** (cresce com acertos seguidos, cai ao ser atingido); em ritmo alto, a
próxima habilidade custa menos energia e ganha um acabamento (efeito extra). Dá motivo para jogar bem em vez de só
usar a recarga.

**1.6 Jogador novo não sabe as teclas (M).** A única ajuda é o tutorial vanilla do Minecraft ("Move with W, A, S and
D"), que aparece por cima do HUD. Proposta: **primeiros 3 minutos guiados** no estilo do mod (atacar, carregar,
defender, parry, esquivar, habilidade), com avisos curtos que só aparecem uma vez e um "praticar no boneco".

**1.7 Detalhes de robustez (P).** Alguns mapas estáticos do servidor (por exemplo as habilidades em preparo) não
mostram limpeza ao sair do jogo; vale conferir para não acumular em servidor longo. Os gametests não cobrem o fluxo de
PvP com dois jogadores de verdade.

## 2. Visual e interface

**2.1 O Minecraft vaza por cima do HUD (P).** Em todos os prints aparece o aviso vanilla do tutorial e o de
"receitas novas", num cinza/branco que briga com o roxo do mod, com a nossa fonte pequena-maiúscula aplicada por cima
(fica roxo sobre cinza). Proposta: desligar o tutorial vanilla, silenciar o aviso de receitas e passar os outros
avisos (conquistas etc.) para o nosso estilo "Recorte".

**2.2 Ícones de armadura pretos (P).** Sem armadura, a linha mostra 10 silhuetas escuras que parecem sujeira. Proposta:
mostrar a linha só quando há armadura, e as vagas vazias bem apagadas.

**2.3 Slots 4–6 vazios (P).** Três losangos apagados e sem função ocupam o canto do HUD o tempo todo. Proposta:
sumir quando não há nada neles e aparecer com a animação normal quando o jogador ganhar algo.

**2.4 O HUD repete a mesma forma (M).** Emblema, extremidade das barras, slots de habilidade e ícone de nível são
**todos losangos/octógonos roxos**. É o sinal mais forte de "feito por receita". Proposta, mantendo a paleta:
- vida como peça principal, bem maior, com a cor mudando e um "tremor" ao perder muita de uma vez;
- estamina como linha fina colada embaixo da vida (não uma segunda barra igual);
- energia como anel ao redor do emblema (não uma terceira barra);
- habilidades em **cartas inclinadas** (como as do menu), cada uma com a cor da habilidade, em vez de losangos iguais;
- a cor da **raça** aplicada na moldura inteira, não só no emblema e nos chevrons.

**2.5 Legibilidade (P).** "Power 281" é roxo sobre céu/chão em qualquer cor e fica difícil de ler; os números das
barras (26/26) são pequenos. Proposta: contorno preto duro em todo texto do HUD e tamanho maior para vida.

**2.6 Partículas de runa em tudo (M).** As runas roxas (as letras "5") aparecem em habilidades de qualquer raça,
inclusive nas douradas do Humano, e viram poluição. Proposta: **vocabulário visual por raça**: Humano = faíscas e luz
dourada; Beast = poeira, garras e cacos de terra; Ondina = gotas e bolhas; Revenant = névoa e almas; Wardenborn = ondas
e cacos de sculk; Ciber-humano = glitch e pixels. Runas só no Místico e nos menus.

**2.7 Falta "impacto" nos golpes (M).** Não encontrei congelamento de quadro no acerto. É o ingrediente que mais dá
peso a um golpe. Proposta: **hit-stop** de 2–3 ticks no acerto forte e na quebra de guarda, flash branco curto no alvo,
números de dano estilizados (pequenos, com cor por tipo), e um puxão de câmera na direção do golpe (já respeitando a
opção "Efeitos de tela").

**2.8 Modelos de personagem (G).** Raças são camadas planas em cima da skin (chifres, orelhas) e o boneco/Doc são
texturas provisórias. O GeckoLib está no projeto mas só o boneco e o Doc usam entidade própria. Proposta: partes 3D
reais (chifres, asas, cauda, orelhas) animadas, com a **sua arte** quando houver; até lá, formas simples consistentes.
Depende de você enviar modelos.

**2.9 Textos de fantasia do ciber-humano estão em português fixo (P).** As frases de ciberpsicose ("SINAL PERDIDO",
"ELES TE VEEM") aparecem em português mesmo com o jogo em inglês, e estão dentro do código, fora dos arquivos de idioma.

## 3. Som e música

**3.1 Todo o som é do Minecraft com tom mudado (G).** São 0 arquivos próprios: níveis, parry, esquiva, habilidades e
menus usam sons vanilla (sino de ametista, rugido de ravager, trovão do tridente). Funciona, mas é isso que faz tudo
soar "genérico". Proposta: criar uma **identidade sonora** pequena e própria (cerca de 25 sons): clique/seleção de
menu, parry, quebra de guarda, esquiva perfeita, golpe leve/forte/carregado, subir de nível e uma assinatura por raça.
Posso gerá-los por síntese (originais, sem copiar ninguém, seguros para o repositório público) como provisórios até
você trocar pelos seus.

**3.2 Sem música (M).** Menu e mundo ficam no som vanilla. Proposta: tema curto de menu e um tema de combate que entra
em luta e sai ao acabar, com a sua música quando existir.

## 4. Como tirar a "cara de IA"

O que mais entrega isso hoje, em ordem:
1. **Repetição de formas:** o mesmo losango roxo em tudo (item 2.4).
2. **Efeitos genéricos:** poeira de bloco, ondas achatadas, runas iguais (itens 2.6, 2.7).
3. **Sons emprestados** (item 3.1).
4. **Nomes de RPG padrão:** "Second Wind", "Limit Break", "Overload Core", "Rail Arm", "Orbital Uplink", "Neural
   Load" são nomes comuns de qualquer jogo. Os textos de classe têm humor e voz; as habilidades poderiam ter também.
   Proposta: **rodada de nomes e descrições** com a voz do UCDM e as piadas internas do seu amigo, em vez de
   descrições só funcionais ("Salta em cima do alvo.").
5. **Simetria demais** em alguns painéis. O estilo "Recorte" já é a cura; falta levá-lo ao HUD e aos avisos.
6. **Arte provisória** (boneco, Doc, ícones por código): trocar por arte sua assim que existir.

Regra de ouro para o que for feito: cada peça nova precisa de **uma decisão de arte que só este mod tomaria** (um
recorte torto, um som estranho, uma piada), e não só de uma cor diferente.

## Ordem sugerida (cada pacote vira uma versão jogável)

| Pacote | O que entra | Custo | Versão |
|---|---|---|---|
| A. Limpeza do HUD | 2.1, 2.2, 2.3, 2.5, 2.9 | P | 0.21.1 |
| B. Impacto | 2.7 (hit-stop, flash, números), 2.6 (partículas por raça) | M | 0.22.0 |
| C. HUD novo | 2.4 (vida, estamina, energia, cartas de habilidade) | M | 0.23.0 |
| D. Som | 3.1 (25 sons próprios) e 3.2 | G | 0.24.0 |
| E. Classes de verdade | 1.1 (10 habilidades de classe + passivas) | G | 0.25.0 |
| F. Treino e guia | 1.3, 1.5, 1.6 | M | 0.26.0 |
| G. Conteúdo | 1.2 (elites, 2–3 chefes, contratos) | G | 0.27.0 |
| H. Equilíbrio | 1.4 (torneio automático) + 1.7 | M | 0.28.0 |
| I. Nomes e textos | rodada de nomes das habilidades | P | junto de E |

Recomendo começar por **A + B**: são rápidos e mudam a sensação do jogo logo. **E** e **G** dependem de decisões
suas (que habilidades cada classe deve ter, que tipo de chefe).

## O que não consegui confirmar

- A sensação de jogar (peso dos golpes, tempos), os sons e o multiplayer: só vi prints e li o código.
- Se há mais lugares com texto fixo em português além do ciber-humano (achei só esse).
- Desempenho em computador mais fraco.
