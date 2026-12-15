# UCDM RPG — Log de Desenvolvimento

Arquivo de continuidade: **onde o desenvolvimento parou** e como continuar (vale para qualquer conta ou sessão do Claude).
Leia este arquivo primeiro em toda sessão nova. Histórico para o jogador: [CHANGELOG.md](CHANGELOG.md).

## Status atual

| Item | Valor |
|---|---|
| Versão atual | **0.26.0** (exportada em 2026-12-15) |
| Mod id | `ucdmrpg` |
| Minecraft / Loader | 26.3 / Fabric Loader 0.20.1, Fabric API 0.169.4+26.3, GeckoLib 5.5.7 (Java 25) |
| Gametests | 27 passando |
| Pendências abertas | números de PvP, equilíbrio de Humano/Ciber-humano e arte provisória |

## Pastas

- Projeto (código, este repositório): onde o Claude trabalha.
- Pasta do mod (só na máquina do dono: libs exportadas, artes originais), ao lado do projeto: `..\UCDM RPG`.
  Os caminhos de cada máquina ficam em `tools/dev-scripts/project.local.json` (fora do git).
  O que o dono puser em `assets\` é só leitura.

## Fluxo de trabalho

Regras em [CLAUDE.md](CLAUDE.md). Dono: versão → testes → export → CHANGELOG + este LOGS → commit + push.
Colaboradores: branch + PR + nota em `mudancas/` (ver [CONTRIBUTING.md](CONTRIBUTING.md)).
Pedidos grandes: uma versão de patch (jar + commit) por etapa importante.

## Onde paramos

- Regra do usuário (2026-12-14): `UCDM RPG\libs` guarda **todas** as versões (nunca apagar nem substituir jar), e o
  perfil do CurseForge é atualizado mesmo com o jogo aberto (`build-and-export.ps1` já faz; não rodar o preparador da
  skill por cima).

- (2026-12-13) 0.1.0: esqueleto Fabric pronto (sem conteúdo de jogo). Cliente de dev abriu sem crash; 2 gametests passam.
- (2026-12-14) 0.2.0: menus personalizados a partir de `UCDM RPG\menu.kra` + `logo ucedeêmica.png` (arte do usuário).
  - [x] 0.1.1 menu principal adaptativo · [x] 0.1.2 título animado · [x] 0.1.3 abertura · [x] 0.2.0 telas de opções
  - [x] 0.2.1 Essential 1.5.3: o botão azul abre `EssentialMenuScreen` (amigos, guarda-roupa, fotos, configurações),
    via reflexão (`EssentialBridge`). O Essential não desenha nada no nosso menu principal (conferido por prints).
  - Não conferido: menu de pausa dentro de um mundo (o Essential deve continuar pondo os botões dele lá), botões
    "voltar" das telas do Essential, sons (ouvidos).
- (2026-12-14) 0.3.0: [x] 0.2.2 clique/rolagem/idioma · [x] 0.2.3 fade preto · [x] 0.2.4 carregamento · [x] 0.3.0 mundos.
  - Mundos: `CreateWorldScreenMixin` (criação vanilla na coluna esquerda) + `WorldPanel`/`WorldEntry`. `SelectWorldScreen`
    é trocada por ela no `GuiMixin`; "Editar / excluir" abre a vanilla. `WindowMixin` reduz a escala só nessa tela.
  - Ranque: `rank/` (arquivo `<mundo>/ucdmrpg/ranks.json`, comando `/ucdm ranque`). Ainda não há progressão que o mude.
  - Carregamento: `LoadingArt`; curiosidades em `menu.ucdmrpg.fact.N` nos arquivos de idioma (ajustar `FACTS`).
  - Conferido por prints e por clique simulado (Singleplayer e Jogar). Não conferido: "Editar / excluir", pausa, sons.
- (2026-12-14) 0.4.0: criação de personagem na primeira entrada no mundo.
  - Dados: `character/` (`Category` = conteúdo PROVISÓRIO de raça/classe/arquétipo/origem + bônus; `Attribute`;
    `CharacterSheet` salvo como attachment no jogador; `Characters` = pacotes, proteção, `/ucdm personagem refazer`).
  - Tela: `client/character/`; retratos das raças em `textures/gui/character/` (desenhos do usuário).
  - Atributos ainda não mudam o jogo (entram na Etapa 1 do GDD). Falta o conteúdo oficial do UCDM (perguntado).
  - O roteiro de prints agora também passa pela criação (inclusive com cliques).
- Próximo depois disso: respostas sobre o UCDM e aprovação do GDD; Etapa 1 do GDD (status, nível, pontos, tela).

- (2026-12-14) 0.12.0: HUD refeito e personalizável, fonte Small Caps, balões, sons, dash e liberação de poder por raça.
  - HUD: `client/hud/` (`Piece` lugares de fábrica, `HudConfig` -> `config/ucdmrpg_hud.json`, `HudStyle`, `RpgHud`,
    `HudEditorScreen` na tecla H, `HudSounds`).
  - Liberação: servidor manda `Fx.RELEASE` e a pose `Move.POWER_<RAÇA>`; desenho em `client/vfx/ReleaseVfx`.
  - Esquiva: `Anims.lunge`; vultos e poeira em `Vfx.follow`/`ghost`.
  - Armadilha: botões movidos da `TabNavigationBar` só recebem clique com `TabNavigationBarMixin`.
  - Conferido por prints a 1600x900 e 1280x720. Não conferido: sons de ouvido, arrastar no editor com mouse de
    verdade, ultrawide, multiplayer.

- (2026-12-14) 0.13.0: 3 habilidades por raça + árvore de habilidades.
  - `skill/SkillTree` (9 nós em bits; preços/níveis PROVISÓRIOS), `Progress.tree`, pacote `Unlock`,
    `Progression.unlock`. `Skill.SLOTS` = 5 (0-2 raça, 3 classe, 4 disparo).
  - Habilidades novas em `skill/RaceSkills` (as antigas continuam em `Skills`; `Skills.boost` = bônus de Força).
  - Tela `client/progress/SkillTreeScreen` (tecla K / botão no treino). Efeitos `Fx.ROAR..RINGS` + formas novas no
    `vfx.fsh`. Teclas: raça Z/X/C, classe B, disparo N, árvore K (nomes novos para não herdar atalhos antigos).
  - Testes: `SkillTreeGameTests` usa as 5 habilidades das 7 raças num jogador simulado.
  - Prints: `WW_MENU_CAPTURE=1` + `WW_SKILLS=1` usa a 2ª e a 3ª habilidade de cada raça numa plataforma.
  - Não conferido: sons de ouvido, equilíbrio (dano/preço), multiplayer, variantes winged/draconic.

- Pedido de 2026-12-14 (teclas, combate, ciber-humano), em etapas:
  - [x] 0.13.1: menu no M, habilidades em ' + 1-6 (`client/combat/SkillBar`), classe/disparo removidos, modo de
    batalha removido (regras de clique em `CombatClient.combatClick/canBlockWith`; arco só pega monstros, jogadores
    e quem está na mira), HUD de baixo a 80% (`Piece.base`), esquiva lateral nova (`Anims.sidestep`), sem vultos.
  - [x] 0.14.0: pacote `cyber/` (`Implant`, `Cyber` = implantes + carga, `Cyberware` = clínica, carga, psicose,
    Doc nas vilas, `/ucdm ripperdoc|implante`), `client/cyber/` (`CyberClient` = falhas/alucinações, `ClinicScreen`),
    efeito de tela `post_effect/glitch1-3` pedido via `GameRendererMixin`. Teclas 1-6: `Skill.of(player, ...)`.
    Pele do Doc e ícones das peças são provisórios (desenhados em código). Preços/cargas PROVISÓRIOS.
    Não conferido: o Doc nascendo numa vila de verdade, sons, multiplayer. Prints: `WW_CYBER=1`.
  - Prints curtos: `WW_MENU_CAPTURE=1` + `WW_HUD=1`.

- Rework do combate aprovado (2026-12-15), ver [PLANO_COMBATE.md](PLANO_COMBATE.md). PvP: equilíbrio só entre raças;
  equipamento, poderes e status pesam; regras "justas" são escolhidas no pedido de duelo pelo menu.
  - [x] 0.15.0: `Combat.stun/hitReaction/comboScale`, comando guardado, velocidade pela Agilidade (vai no pacote
    `Animate`), previsão no cliente (`CombatClient.predictSwing/predictDodge`), `TrainingDummy` (`/ucdm treino`,
    pele provisória `tools/menu/make_dummy.py`). Teste: `FightGameTests` (o jogo protege o jogador recém-entrado:
    esperar 70 ticks antes de bater nele).
  - [x] 0.16.0: postura/guarda quebrada/parry/esquiva/explosão em `Combat.allowDamage`; HUD em `client/hud/CombatHud` (peças POSTURE, COMBO, CALLOUT), pacotes Status/Hits/Callout.
  - [x] 0.17.0: `Combat.special` (sequências pela conta `chain`), `Combat.cancelForSkill`, `client/combat/LockOn` (tecla R), peça TARGET.
  - [x] 0.18.0: `combat/Ranged` (tiro perfeito pelo tempo puxando, cabeça, flecha devolvida), `Grip.RANGED` + `Move.KICK`.
  - [x] 0.19.0: preparo em `Skill.windup` e `Skills.CASTS` (interrupt/armored/struggle/finishCast), `Combat.busy/lock`, pacote Casting, peça CAST.
  - [x] 0.20.0: `combat/Duels` (regras, rodadas, pacotes), `client/duel/` (DuelScreen, DuelInviteScreen, DuelClient), `Skill.pvp()` e ajustes de raça em PvP. Prints: `WW_FIGHT=1`.

  - [x] 0.20.1: crash do menu M (TrainingScreen.hover tinha 16 posições, a 17ª é Duelo), soco leve só ao soltar o botão (`CombatClient.pendingLight`), fade preto só fora de mundo (`MenuTransition.smooth`), HUD chapado + ícones vanilla de armadura/comida/ar.

  - [x] 0.21.0: herói por mundo (`rank/HeroStore` grava `ucdmrpg/heroes.json` ao sair; `client/menu/HeroCard` + `client/ui/Doll` desenham o boneco 3D só com polígonos texturizados, sem entidade), `WorldDecor`/`WorldPanel` redesenhados, `ChangelogScreen` com busca/assuntos (lê `<!-- tags: -->`), `MenuTransition` é a cortina de faixas. Armadilha: `new ItemStack` falha fora de mundo ("Components not bound yet"): proteger com try/catch em telas de menu. Prints: `WW_MENU_CAPTURE=1 WW_WORLDS=1`.

- (2026-12-15) 0.21.1: limpeza do HUD: ToastManagerMixin bloqueia tutorial/receitas do vanilla, armadura e slots vazios só aparecem quando há o que mostrar, frases de ciberpsicose em lang (cyber.ucdmrpg.glitch.N). Próximo: 0.22.0 impacto (hit-stop, flash, números, partículas por raça); plano geral em PROPOSTA_POLIMENTO.md.

- (2026-12-15) 0.22.0: impacto: Impact (main) manda Fx.NUMBER no AFTER_DAMAGE; client/vfx/Impact faz hit-stop (PlayerAnims.hold), soco de câmera/FOV (CameraMixin), clarão e números projetados em tela. Partículas por raça via Skill.particle()/particleFor(cor). Teste ImpactGameTests. Hit-stop só segura animações do mod (corpo de mobs vanilla não congela).

- (2026-12-15) 0.23.0: HUD: vida grande + estamina em fio (RpgHud.health), emblem() inclinado, habilidades em cartas (card/CARD_W), rim() puxa raceTint, Piece HEALTH 116x21 e armadura/comida/ar mais altos. Próximo: 0.24.0 habilidades de classe e nomes.

- (2026-12-15) 0.24.0: habilidades de classe (teclas 4/5) e arquétipo (tecla 6): enum Skill (BREAKER..SWAP), skill/ClassSkills, Skill.ofClass/ofArchetype/unlockLevel (níveis 3/8/12), Combat.damagePosture/refillPosture, Progression.refundEnergy; ciber paga com carga neural (Cast.load). Ícones provisórios gerados por script (textures/gui/skill). Testes ClassSkillGameTests. Próximo: 0.25.0 treino/ritmo/guia.

- (2026-12-15) 0.25.0: ritmo (combat/Rhythm, attachment sincronizado, bônus em Skills.use), treino (Progression.fatigue e style; Combat.callout dá ritmo e pontos nos tempos certos), guia inicial client/hud/Guide (config/ucdmrpg_guide.json, Piece.GUIDE). Testes RhythmGameTests. Próximo: 0.26.0 torneio de equilíbrio e robustez.

- (2026-12-15) 0.26.0: BalanceGameTests gera balance-report.md (build/run/gameTest); Skills.forget() limpa CASTS/BOLTS/CHANNELS no DISCONNECT. Primeira leitura: human 0.06x, cyber 0.29x, beast/horned e revenant 1.5x da mediana; demihuman=0 é limite do piloto (isolado causa dano). Duelo/PvP de 2 jogadores já era coberto por FightGameTests.duelo.

## Menus (onde fica cada coisa)

- Arte: `python -X utf8 tools/menu/export_art.py` recorta o menu.kra (rodar quando a arte mudar; gera `menu/MenuArt.java`
  com as posições). `tools/menu/make_widgets.py` gera botões/barras/campos (placeholder) em `assets/minecraft/textures/gui`.
- `menu/MenuLayout.java` (comum, testado em várias resoluções): desenho 3840x2160 em pixels reais, sem esticar.
- `client/menu/`: `UcdmTitleScreen`, `TitleLogo` (outline/brilho/raios/runas), `MenuIntro` (abertura), `MenuTheme`
  (xadrez e moldura), `MenuScreens` (outras telas), `ChangelogScreen` (lê o CHANGELOG.md), `MenuCapture` (prints).
- Prints automáticos: `$env:WW_MENU_CAPTURE='1'` e `client-check.ps1 -Seconds 45 -Window 1600x900`
  -> `run/screenshots/menu_*.png`; o jogo fecha sozinho. O roteiro cria um mundo em `run/saves` a cada execução.


## Sistemas da 0.6.0 a 0.11.0 (pedido de 2026-12-14)

- **Padrão do usuário**: tudo novo vem com feedback visual e sonoro no nível atual (partículas do jogo + próprias +
  VFX com shader, estilo semi-vanilla).
- Atributos/treino: `progress/` (Progress, Vitals, Stats, Progression, Damage, Perks). TP ao bater/derrotar; V abre
  `TrainingScreen`; G libera o poder (50% = metade do bônus, 100% = tudo). `/ucdm tp <n>`.
- HUD: `client/hud/RpgHud` substitui corações, armadura, fome, XP e hotbar quando há personagem.
- Combate: `combat/` (Move = golpes e tempos, Grip = arma, Combat = servidor, Fx = efeitos pela rede) e
  `skill/` (Skill, Skills, Cooldowns). Teclas: R luta, Alt esquerdo esquiva, Z/X/C habilidades.
- Animação: `client/anim/` (Anim = quadros-chave com easing; Anims = golpes; PlayerAnims = aplica no modelo).
- VFX: `client/vfx/` + `shaders/core/vfx.*` (formas ARC, RING, ORB, BURST, FLAME, SHIELD, BOLT).
- Cutscene: `client/cutscene/` (Cutscene = câmera Catmull-Rom e efeitos; IntroAnims = animação de cada raça).
- Prints: `WW_MENU_CAPTURE=1` + `client-check.ps1 -Seconds 115`; com `WW_CUTSCENE=1` passa pelas sete chegadas.

## Armadilhas do 26.3 descobertas neste pedido

- Profundidade invertida: pipeline próprio precisa de `CompareOp.GREATER_THAN_OR_EQUAL`, senão some atrás de tudo.
- `Util.getMillis()` muda de origem depois de carregar: passo de animação de HUD tem de ser limitado a >= 0.
- `hurtMarked` virou `syncVelocity`; `invulnerableTime` virou `setInvulnerableTime`; `PoseStack.rotateDegrees`.

## Raças (0.5.0)

- Lista do usuário (a lore do UCDM é de um amigo do autor): Cyberhuman (humano com implantes cibernéticos), Humano, Demi-Human
  (cachorro, gato, raposa; estilo neko), Beast (chifres/asas etc. por sub-espécie), Ondina (respira na água, nada
  rápido), Revenant (morto-vivo), Wardenborn (sculk: localiza os outros; mais forte e arcano).
- Só a escolha existe; **os poderes ainda não foram feitos**. Bônus, sub-espécies de Beast, classes, arquétipos e
  origens são provisórios (`Category.java` + lang). Retratos: `tools/menu/make_races.py`.

## Interface nova: seguir `ESTILO_UI.md`

Toda tela/HUD/aviso novo usa o estilo "Recorte" e as peças de `client/ui/UiKit` (pedido do usuário: bonito,
profissional, original, dinâmico, "não pode parecer IA").

## Código

- `src/main/java/kmod/com/ucdmrpg/` (comum e servidor), `src/client/java/.../client/` (telas, HUD, render), `src/gametest/` (testes).
- Comandos: `tools/dev-scripts/test.ps1`, `build-and-export.ps1`, `tools/dev-scripts/client-check.ps1`, `tools/dev-scripts/release.ps1`.
- Modelagem e textura: `tools/model/GUIA.md` (skill `modelo-por-referencia`); pixel art 16x16: skill `minecraft-16x-pixel-art`.
- Perfil no CurseForge: "UCDM RPG" (26.3, fabric-0.20.1), o CurseForge instala o Fabric API sozinho (não copiar outro); o GeckoLib foi copiado para `mods` à mão; o export troca só o jar do mod. Ao subir versão do Fabric API/GeckoLib, trocar lá também.

- (2026-12-13) Painel de progresso e aviso de fim com tema de Minecraft (ferramenta, não muda o jar): `tools/dev-scripts/hud/`
  (`hud.cs` lógica, `scene.cs` cenário/animações, `art/` texturas vanilla + 3 personagens do usuário). Mesma cópia na skill
  `mod-workflow`; os outros mods ainda têm o painel antigo.

## Armadilhas técnicas deste projeto

- Não desenhar formas com muitos `fill` (tiras): o 26.3 compara cada elemento com os outros e o FPS despenca. Usar
  `UiKit.polygon` (um `Mesh` por forma).

- Botão esquerdo do mouse no 26.3 é **1** (`InputConstants.MOUSE_BUTTON_LEFT`), não 0. Comparar sempre com a constante.

- O Essential **não abre no cliente de desenvolvimento** ("Failed to find tiny mappings"): para testar, copiar o jar para
  `run/mods`, rodar `tools/dev-scripts/gw.ps1 runProdClient` e **tirar o jar de `run/mods` depois** (senão o
  `client-check.ps1` quebra).

- 26.3 desenha a interface por `GuiGraphicsExtractor` (`extractRenderState`, `extractBackground`); telas abrem por
  `minecraft.gui.setScreen`. O menu vanilla é trocado no `GuiMixin`; a tela nova não herda de `TitleScreen`.
- Nas texturas de botão o contorno tem 2 px: a borda do recorte em 9 partes (.mcmeta) precisa ser pelo menos 2.

- O fluxo da skill é de NeoForge 1.21.1; aqui é Fabric: gametest é `runGameTest` (o `build` já roda), logs dos testes em `build/run/gameTest/logs`.
- Gradle/Loom precisa rodar no JDK 25 (`Use-Jdk21` em `project.ps1` já aponta para ele, apesar do nome) e, quando o usuário do Windows tem acento, com pastas só ASCII (`project.ps1` cuida disso).
- Sem mapeamentos: 26.3 usa os nomes oficiais (`Identifier`, não `ResourceLocation`). Yarn não existe para 26.x.
- `bbmodel_to_java.py`, `bb_to_geo.py` etc. vieram dos mods NeoForge: conferir a saída antes de usar no Fabric.
