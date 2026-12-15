# UCDM RPG — Changelog

Mudanças de cada versão, do jeito que o jogador entende (o mais novo em cima).

## 0.26.0 — Torneio de equilíbrio
<!-- tags: equilibrio,desenvolvimento -->

- **Torneio de equilíbrio** (para desenvolvedores): um teste automático faz cada raça usar suas três habilidades por 15 segundos num alvo parado e escreve uma tabela em `build/run/gameTest/balance-report.md`. Só falha com erro grosso (uma raça com mais de 4 vezes a mediana). Mede só dano de habilidade, sem defesa nem golpes, então não substitui jogar. Primeira leitura: Humano e Ciber-humano ficam bem abaixo (0,06x e 0,29x da mediana) e Beast chifrudo e Revenant ficam bem acima (1,5x); o semi-humano aparece como 0 por limitação do teste, embora suas habilidades causem dano quando usadas isoladas.
- **Servidor mais limpo:** quem sai do jogo não deixa mais preparo de habilidade, projétil nem canal para trás.

## 0.25.0 — Ritmo, treino e guia
<!-- tags: jogabilidade,hud -->

- **Guia dos primeiros passos:** na primeira vez, seis dicas aparecem uma de cada vez no lado da tela (golpear, carregar, defender, esquivar, usar habilidade, travar a mira) e somem sozinhas quando você faz o que pedem, com um clarão e um som. Termina quando você cumpre tudo ou depois de uns 4 minutos. Para ver de novo, apague o arquivo `ucdmrpg_guide.json` da pasta de configurações do jogo.
- **Ritmo da luta:** um fio dourado em cima da vida cresce com golpes que acertam, parries, esquivas perfeitas e tiros na cabeça; cai se você fica parado e pela metade quando você apanha. Passando da marca, pisca, e a **próxima habilidade custa 25% menos energia e sai 15% mais forte** (aparece o aviso RITMO!).
- **Treino mais justo:** bater sempre no mesmo alvo rende cada vez menos (até 30%); trocar de alvo ou esperar restaura. Parry, esquiva perfeita, quebra de guarda e tiro na cabeça agora rendem pontos extras, com espera de 2 segundos e retorno menor se vierem em fila.

## 0.24.0 — Habilidades de classe
<!-- tags: habilidades,jogabilidade -->

- A classe agora muda o jogo: cada uma ganha **2 habilidades próprias** nas teclas 4 e 5, e o arquétipo ganha **1** na tecla 6. Valem para qualquer raça, inclusive ciber-humano (que paga com carga neural).
  - Lutador: **Rompe-Guarda** (racha a postura) e **Fúria**.
  - Atirador: **Rajada** (cinco disparos em leque) e **Tiro Certeiro**.
  - Místico: **Explosão Arcana** e **Selo Rúnico** (escudo de absorção).
  - Guardião: **Muralha** (resistência e postura cheia) e **Provocar** (puxa os monstros e rende escudo).
  - Engenheiro: **Mina de Pulso** (carga que explode) e **Overclock** (as outras recargas caem 45%).
  - Herói: **Último Fôlego**. Rival: **Desafio** (marca o alvo). Andarilho: **Passo Longo** (até 9 blocos). Sábio: **Meditação**. Trapaceiro: **Troca** (você e o alvo trocam de lugar).
- Liberam por nível: tecla 4 no nível 3, tecla 5 no nível 8 e tecla 6 no nível 12. Até lá a carta mostra o nível que falta.
- 15 ícones novos (provisórios, desenhados por código) e textos nas duas línguas.
- Nomes em inglês mais próprios: "Second Wind" virou "Deep Breath" e "Limit Break" virou "Beyond Limits".

## 0.23.0 — HUD novo
<!-- tags: hud,visual -->

- HUD de baixo redesenhado: a vida virou a peça principal (barra larga, número grande) e a estamina é um fio verde colado embaixo dela, em vez de uma segunda barra igual.
- As habilidades deixaram de ser losangos: agora são cartas inclinadas na cor de cada habilidade, com etiqueta numerada, brilho dourado quando a barra está aberta, sombra de recarga que sobe e pulso branco quando ficam prontas.
- As etiquetas da vida e da energia também saíram do losango e ganharam a forma inclinada das cartas.
- A moldura de todas as peças agora puxa a cor da sua raça (ciano para ciber-humano, vermelho para beast...) e vira vermelha em luta.
- Armadura, comida e fôlego sobem um pouco para não encostar na vida maior. Se você tinha mudado o lugar das peças no editor (tecla H), pode usar "restaurar" para ver o novo arranjo.

## 0.22.0 — Peso nos golpes
<!-- tags: combate,visual -->

- Golpes agora têm peso: no acerto o corpo "segura" por um instante (1 tick no leve, 3 no forte e no parry), a câmera dá um soco, a lente aperta um pouco e, nos acertos fortes, a tela clareia. Se você é o atingido, as bordas ficam vermelhas.
- Números de dano flutuam sobre quem levou o golpe: brancos nos comuns, dourados nos fortes (a partir de um quarto da vida do alvo) e vermelhos quando é você quem apanha.
- As habilidades de cada raça deixam de soltar runas e passam a brilhar do jeito da raça: faíscas (humano), pixels (ciber-humano), patas (semi-humano), poeira (beast), gotas (ondina), ossos (revenant) e cacos (wardenborn). As runas ficam para o Místico e para os menus.
- Tudo isso respeita a opção "Efeitos de tela" do jogo.

## 0.21.1 — Limpeza do HUD
<!-- tags: hud -->

- O tutorial do Minecraft ("Mova-se com W, A, S e D") e os avisos de "receitas novas" não aparecem mais por cima do HUD.
- A linha de armadura só aparece quando você tem armadura; antes eram 10 silhuetas pretas paradas na tela.
- Os espaços de habilidade vazios (4 a 6) sumiram do canto da tela; aparecem quando você abre a barra com a tecla de habilidades.
- "Poder" na tela ficou num roxo mais claro, mais fácil de ler.
- As frases de falha neural do ciber-humano agora seguem o idioma do jogo.

## 0.21.0 — Painel do herói, mundo e novidades
<!-- tags: menu,interface -->

- **Painel do herói na tela de mundos:** ao escolher um mundo você vê o personagem daquele mundo em **3D, girando** (arraste para virar), com a skin, os traços da raça, a armadura e os itens das mãos. Ao lado: raça, classe, poder, os seis atributos e as habilidades equipadas. O herói é gravado quando você sai do mundo, então mundos antigos só mostram o personagem depois da próxima saída.
- **Criação de mundo redesenhada:** painel das opções com a etiqueta "Novo mundo" que pula no ritmo, cunha vermelha diagonal ao fundo, lista de mundos que entra deslizando e painéis em recorte (sombra dura, moldura clara).
- **Novidades (changelog) reorganizado:** lista de versões à esquerda, a versão aberta à direita com cada mudança separada, **busca** por texto, **filtro por assunto** (combate, HUD, menu...), setas do teclado para navegar.
- **Transições entre menus:** no lugar do fade preto, uma cortina de faixas inclinadas (escuro, vermelho e branco) varre a tela e some. Só nos menus fora de um mundo.
- HUD mais enxuto em recortes chapados e ícones originais do Minecraft para armadura, comida e bolhas (da 0.20.1).

## 0.20.1 — Correções do menu, soco e HUD
<!-- tags: correção,hud,menu -->

- Corrigido o travamento ao abrir o menu (M): a lista de botões do menu não tinha lugar para o botão Duelo.
- Segurar o ataque para carregar não dá mais um soco leve antes: o golpe leve sai ao soltar o botão, e segurando vira golpe carregado.
- O fade preto agora só acontece nos menus do jogo fora de um mundo; dentro do jogo as telas abrem na hora.
- A tela principal agora "acende" com um fade suave enquanto sobe depois da tela preta da abertura.
- Papel cortado da versão consertado (sobrava um pedaço de letra ao lado) e o texto da versão ficou centralizado junto do papel.
- HUD: armadura, comida e bolhas de ar usam os ícones originais do Minecraft.
- HUD: placas, barras, losangos e slots com visual chapado em recortes (sombra dura e dois tons), sem degradê e brilho.

## 0.20.0 — PvP e duelo
<!-- tags: combate,pvp -->

- **Duelo pelo menu:** M → **Duelo**. Escolha o jogador, monte as regras e envie. Quem recebe vê um aviso no alto da tela e aperta **J** para ver as regras e aceitar.
- **Regras do duelo:** atributos como estão ou igualados; equipamento como está ou igualado (sem armadura, arma padrão, nada sai do inventário); poderes todos, sem supremas ou nenhum; cura normal ou desligada; 1, 3 ou 5 rodadas. Atalhos **Livre** e **Justo**.
- No duelo ninguém morre: contagem, vida e recargas cheias a cada rodada, placar no alto e resultado no fim.
- **Fora do duelo, equipamento, poderes e status pesam de verdade.** O equilíbrio é só entre as raças: as habilidades mais fortes dão menos dano contra jogadores, o bônus de dano do Wardenborn é menor e o Revenant volta com menos vida se um jogador o derrotar. Números provisórios, para ajustar jogando.

## 0.19.0 — Habilidades com preparo
<!-- tags: habilidades -->

- **Toda habilidade tem um preparo visível**, com barra na tela e aviso na placa do alvo travado. Dá para reagir.
- **Apanhar no preparo cancela** e devolve metade da recarga; esquivar também desiste. As supremas (3ª) só param com golpe forte.
- **Emendada num golpe que acertou**, a habilidade sai na metade do tempo.
- **Ajustes:** Caçada Selvagem perdeu a imunidade; Limite dura menos e não dá resistência; a Prisão de Bolha é curta e sai apertando a esquiva; Dreno e Legião curam menos contra jogadores.

## 0.18.0 — Luta à distância
<!-- tags: combate -->

- **Tiro perfeito:** solte o arco quando as pontas douradas fecharem na mira (e o sino tocar). Bate mais e gasta muito a defesa.
- **Acerto na cabeça** com flecha ou tridente dá 25% a mais.
- **Chute:** clique esquerdo com arco ou besta na mão para afastar quem chegou perto.
- **Parry devolve flechas** para quem atirou.

## 0.17.0 — Combos, armas e travar mira
<!-- tags: combate -->

- **Sequências** (E = clique, F = segurar): E F investe e gasta a defesa; E E F joga o alvo para cima; pulando + F golpeia para baixo; agachado + F dá uma rasteira.
- **Contra-ataque:** o primeiro clique logo depois de uma esquiva é mais forte.
- **Emendar habilidade:** um golpe que acertou pode ser cortado numa habilidade.
- **Armas:** punhos têm combo de cinco golpes, machado quebra defesa, maça atordoa mais, lança rende pouco colada no alvo.
- **Travar a mira:** tecla **R**. Aparece a placa do alvo, com vida e postura.

## 0.16.0 — Defesa: postura, parry e esquiva
<!-- tags: combate -->

- **Postura:** defender gasta uma barra própria, embaixo da mira. Se ela acabar, a **guarda quebra**: você fica sem agir e apanha mais. A defesa só protege de frente.
- **Golpe forte carregado até o fim** fica vermelho e não pode ser defendido, só esquivado ou interrompido.
- **Parry:** aperte a defesa na hora do golpe (a espada dá um pouco mais de tempo). Apertar sem parar não funciona.
- **Esquiva:** protege por menos tempo, custa mais e fica mais cara se repetida. A perfeita abre um contra-ataque mais forte.
- **Explosão:** preso num combo, aperte a esquiva para se soltar (muita estamina, uma vez a cada 20 s).
- Contador de combo e avisos de luta na tela (podem ser movidos no editor do HUD).

## 0.15.0 — Base do novo combate
<!-- tags: combate -->

- **Apanhar interrompe:** quem leva um golpe para o que estava fazendo por um instante. Golpes seguidos valem cada vez menos (até 60%).
- **Resposta imediata:** o golpe e a esquiva começam na hora, mesmo em servidor, e um clique dado um pouco cedo não se perde.
- **Agilidade** agora acelera mesmo os golpes.
- **Boneco de treino:** `/ucdm treino`. Clique nele para trocar o modo (parado, defende, ataca, faz parry); agachado + clique para tirar. Ele mostra o combo e o dano.
- A esquiva perfeita não dá mais estamina de lucro, e o parry de um golpe à distância não atordoa quem o lançou.

## 0.14.0 — Ciber-humano: implantes, ripperdoc e ciberpsicose

### Ciber-humano
- Começa **sem habilidade nenhuma** e não libera nada por nível. Os poderes vêm de **implantes**.
- **Doc, o ripperdoc**: aparece em vilas (o jogo avisa quando há um perto). Clique com o botão direito nele para comprar implantes com esmeraldas, fazer a cirurgia e se tratar.
- Três implantes: Núcleo de Sobrecarga (12), Braço-Canhão (28) e Elo Orbital (48). Cada um ocupa uma tecla de 1 a 6, na ordem da cirurgia.
- A tecla **K** mostra os implantes instalados.

### Carga neural e ciberpsicose
- Ciber-humano não gasta energia: cada uso de implante (e liberar poder acima de 50%) soma **carga neural**, que baixa devagar quando você para.
- Metade do limite: a visão começa a falhar. Três quartos: falhas fortes, alucinações e sons que não existem.
- No limite: **ciberpsicose**. O corpo se mexe sozinho, implantes podem falhar e dar choque, e só passa quando a carga cai bem (ou com o tratamento do Doc).
- O atributo Energia aumenta o limite; Controle faz a carga baixar mais rápido.
- A opção do jogo "Efeitos de distorção" em 0 desliga as falhas na tela.

### Para testar
- `/ucdm ripperdoc` chama o Doc na sua frente; `/ucdm implante overload` dá uma peça.

## 0.13.1 — Teclas novas, combate sem modo de batalha, esquiva e HUD

### Teclas e combate
- O modo de batalha acabou: dá para lutar e defender a qualquer momento. Clicar num bloco continua minerando e colhendo; botão direito em portas, baús, plantações, aldeões, montarias e vara de pesca funciona como no jogo. A tecla **R** ficou livre.
- Menu do jogador (atributos) agora na tecla **M**.
- Habilidades: aperte **'** (à esquerda do 1) e depois um número de **1 a 6**. Segurando ' dá para usar várias seguidas.
- As habilidades de classe e o disparo de energia (antigos B e N) saíram do jogo.

### Visual
- Hotbar e tudo que fica em cima dela ficaram menores.
- A esquiva perdeu os vultos e ganhou um passo lateral novo, inclinando para o lado certo.

## 0.13.0 — 3 habilidades por raça e árvore de habilidades

### Cada raça com 3 habilidades
| Raça | 1ª | 2ª | 3ª |
|---|---|---|---|
| Humano | Segundo Fôlego | Grito de Guerra | Superar Limites |
| Cyberhuman | Sobrecarga | Canhão de Trilho | Ataque Orbital |
| Demi-Human | Bote | Garras Cruzadas | Caçada Selvagem |
| Beast | Investida / Voo Alado / Sopro | Rugido Bestial | Racha-Terra |
| Ondina | Jato de Maré | Prisão de Bolha | Maré Alta |
| Revenant | Dreno | Mãos do Túmulo | Legião de Almas |
| Wardenborn | Ecolocalização | Estrondo Sônico | Erupção Sculk |

### Árvore de habilidades
- Abre com a tecla **K** ou pelo botão **Habilidades** no menu de treino (V).
- As habilidades de raça começam bloqueadas e são liberadas em ordem, com pontos de treino e nível.
- Cada uma tem duas melhorias: **Força** (+35% de dano, cura e duração) e **Fluidez** (-25% de recarga, -15% de energia).
- Cada habilidade nova tem efeito, partículas, sons e pose próprios.
- O HUD mostra as cinco habilidades em favo; as bloqueadas aparecem com cadeado.

### Teclas
- Habilidades de raça: **Z**, **X**, **C**. Classe: **B**. Disparo de energia: **N**.
- `/ucdm personagem refazer` devolve os pontos gastos na árvore.

## 0.12.0 — HUD novo e personalizável
<!-- tags: hud,efeitos -->

- HUD redesenhado: vida e energia grandes acima da hotbar, fileiras de armadura e fome no lugar de sempre, ficha com retrato no canto, medidor de poder em setas, estamina em arco ao lado da mira. Tudo maior, com contorno no texto, sombra e volume.
- Personalização do HUD (tecla H, ou o botão no menu de treino): mover, mudar o tamanho, girar e esconder cada peça, salvar presets e voltar ao padrão.
- Fonte própria em Small Caps na interface do mod.
- Liberar poder (G) agora é diferente para cada raça: pose, aura, partículas, sons e borda da tela na cor dela, com um estouro aos 50% e aos 100%.
- Esquiva e avanço no estilo do Minecraft: salto curto, vultos quadrados, riscos em blocos, poeira e migalhas do chão.
- Sons novos: abrir e fechar o menu, ligar o modo de luta, tecla sem efeito, coração com vida baixa, ganho de pontos, fôlego.
- Balões de informação ao passar o mouse na raça, classe, arquétipo e origem do menu de treino.
- Correções: as abas Mundo e Mais da criação de mundo voltaram a funcionar; os textos x1, x10 e x100 acompanham os botões.

## 0.11.0 — Cutscenes de chegada
<!-- tags: cutscene -->

- Cutscene de chegada depois da criação do personagem, uma para cada raça: câmera em terceira pessoa, animação própria, efeitos, sons e o nome da raça na faixa; um fade preto devolve a primeira pessoa. Espaço pula.
- O personagem fica protegido enquanto a cena passa.

## 0.10.0 — Efeitos com shader
<!-- tags: efeitos -->

- Efeitos visuais desenhados com shader próprio, em estilo pixelado: cortes, impactos, ondas de choque, orbes, auras, barreira, sopro e raios.
- Partículas próprias (faíscas, lascas, fiapos de energia e runas) e tremor de câmera nos golpes fortes (segue a opção "Efeitos de tela").

## 0.9.0 — Combate e poderes
<!-- tags: combate -->

- Modo de luta (tecla R): combo de 3 golpes, golpe forte segurando o ataque, estilo diferente para punhos, espada, machado, maça e lança.
- Defesa no botão direito (no tempo certo vira contra-golpe) e esquiva no Alt esquerdo (esquiva perfeita atordoa o inimigo).
- Animações próprias em terceira e primeira pessoa.
- Habilidades: Z (raça), X (classe), C (disparo de energia). Poderes e passivas de todas as raças, classes, arquétipos e origens.

## 0.8.0 — HUD de MMORPG
<!-- tags: hud -->

- HUD de MMORPG no estilo do mod: retrato com os traços da raça, nível, nome, classe, raça e arquétipo.
- Vida, energia e estamina em barras com números (1.2k, 3.4M...), defesa e fome, porcentagem do poder e poder de luta.
- Hotbar nova, três espaços de habilidade (Z, X, C) com recarga, avisos de pontos de treino e de novo nível.
- Vale quando você já tem personagem; no criativo mostra só o que faz sentido.

## 0.7.0 — Treino, atributos e nível
<!-- tags: treino -->

- Treino no estilo Dragon Mine Z: bater e derrotar criaturas rende pontos de treino; tecla V abre o menu para gastá-los nos seis atributos (x1, x10, x100).
- Os atributos agora valem no jogo: dano, defesa, vida máxima, velocidade, energia, crítico e recarga. Há nível e poder de luta.
- Porcentagem do poder: segure G para liberar até 100% (agachado, G segura o poder). Acima de 50% gasta energia.
- Teste: /ucdm tp 5000 dá pontos de treino.

## 0.6.0 — Descrições e status decorados
<!-- tags: personagem -->

- Criação de personagem: cada raça, classe, arquétipo e origem ganhou uma frase de efeito, descrição e os traços que ela dá.
- Os atributos têm cor e ícone próprios no gráfico, e o que a escolha acrescenta aparece em dourado, com o ícone pulsando.

## 0.5.0 — Raças do UCDM
<!-- tags: personagem -->

- Raças novas na criação de personagem: Cyberhuman, Humano, Demi-Human, Beast, Ondina, Revenant e Wardenborn.
- Demi-Human tem sub-espécies Cachorro, Gato e Raposa; Beast tem Chifres, Asas e Dracônico. Clique na tira embaixo do nome (ou use Q e E).
- Cada raça mostra o rosto da sua skin com os traços dela (orelhas, chifres, asas, implantes...).
- Quem já tinha personagem com uma raça antiga (Broto, Barro, Fera) vai criar de novo ao entrar no mundo.
- Ainda não funcionam no jogo: os poderes das raças (respirar na água, localizar pelo sculk, implantes) e os atributos.

## 0.4.0 — Criação de personagem
<!-- tags: personagem, menu -->

- Ao entrar em um mundo pela primeira vez abre a criação de personagem: raça, classe, arquétipo, origem e a ficha final, com gráfico de atributos.
- Raças, classes, arquétipos e origens ainda são provisórios. Os atributos ficam salvos no personagem, mas ainda não mudam o jogo.
- Enquanto cria o personagem, o jogo pausa (um jogador) ou o personagem não leva dano (multijogador, por até 5 minutos).
- Com comandos liberados, /ucdm personagem refazer apaga o personagem e abre a criação de novo.

## 0.3.0 — Tela de mundos e ranques
<!-- tags: menu -->

- Nova tela de mundos: a criação de um mundo novo à esquerda (abas embaixo), os seus mundos no meio com foto, tempo de jogo, nome e ranque, e um quadro com os detalhes do mundo escolhido.
- Botões "Jogar" e "Editar / excluir" (este abre a lista original do jogo). Dois cliques em um mundo também entram nele.
- Ranques do personagem, de Carvão a Netherite. Por enquanto todos começam em Carvão; com comandos liberados dá para testar com /ucdm ranque <nome> (por exemplo, /ucdm ranque diamond).

## 0.2.4 — Telas de carregamento
<!-- tags: menu -->

- Tela de carregamento nova ao criar e carregar mundos, salvar e recarregar pacotes de recursos, com curiosidades sobre o UCDM.

## 0.2.3 — Transições entre menus
<!-- tags: menu -->

- Os menus agora trocam com um fade preto suave.

## 0.2.2 — Clique, rolagem e idioma
<!-- tags: menu -->

- Corrigido: os botões do menu principal, do Essential e das novidades agora funcionam com o clique do mouse.
- Corrigida a barra de rolagem (aparecia quebrada no menu de idiomas).
- Os textos do menu agora acompanham o idioma do jogo (português ou inglês).
- A borda do título troca a cada segundo, sem o pulinho.

## 0.2.1 — Essential no menu
<!-- tags: menu -->

- O botão azul do menu agora abre o menu do Essential, no estilo do UCDM: amigos e mensagens, guarda-roupa, fotos e configurações.
- O Essential continua opcional: sem ele, o botão só avisa que não está instalado.

## 0.2.0 — Menus do UCDM
<!-- tags: menu -->

- Menus novos completos: opções, mundos, servidores e criação de mundo ganharam o fundo, a moldura, os botões e os sons no mesmo estilo do menu principal.
- No jogo pausado, o menu de pausa e as opções recebem a mesma moldura e os mesmos botões.
- O menu principal, o título animado e a abertura das versões 0.1.1 a 0.1.3 fazem parte desta atualização.
- Ainda falta: abrir o Essential pelo botão azul (depende de instalar o Essential).

## 0.1.3 — Abertura do jogo
<!-- tags: menu -->

- Abertura ao iniciar o jogo: tela preta com a logo da equipe entrando e saindo suave, depois o menu sobe de baixo para cima e cada peça chega no lugar com rastro pontilhado. Clique ou qualquer tecla pula.

## 0.1.2 — Título animado
<!-- tags: menu -->

- O título ganhou vida: a borda branca troca de desenho a cada 3 segundos e ele balança de leve.
- De vez em quando um brilho passa pelo título; com o mouse em cima ele cresce e solta raios de luz roxa.
- As runas se mexem e soltam letras de encantamento.

## 0.1.1 — Menu principal do UCDM
<!-- tags: menu -->

- Menu principal novo, com a arte do UCDM: título, botões Singleplayer e Multiplayer com a seta indicando o escolhido, ícones de opções, Essential e sair do jogo.
- Cabe em qualquer resolução sem esticar.
- Fundo xadrez escuro que troca de cor devagar, moldura branca e cubos nos cantos.
- Cada botão anima e faz som quando o mouse passa por cima; também funciona pelo teclado.
- Versão do mod no topo; clicando no papel aparecem as novidades.

## 0.1.0 — Começo do projeto

- Primeira versão do mod para Minecraft 26.3 (Fabric). Ainda não tem conteúdo de jogo: é a base para as próximas etapas.
- Precisa de Fabric API e GeckoLib instalados.
