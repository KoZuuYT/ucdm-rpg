# Rework do combate — plano para aprovação

20 ticks = 1 segundo. Os números são pontos de partida para ajustar jogando.

## 1. O que há de errado hoje (visto no código)

| Problema | Efeito no jogo |
|---|---|
| Levar golpe só deixa lento e fraco; não interrompe nada | No mano a mano os dois só trocam pancada |
| Esquiva perfeita custa 20 de estamina e devolve 30, zera a espera e atordoa o atacante | Quem acerta o tempo fica quase intocável |
| Invencibilidade da esquiva dura 9 ticks, do começo ao fim do impulso | Perdoa demais |
| Defesa pode ser apertada sem parar, e cada aperto abre um novo parry de 6 ticks | Parry por insistência |
| Parry de habilidade à distância atordoa quem usou, mesmo a 30 blocos | Sem sentido |
| Habilidades saem na hora, até no meio da defesa ou de um golpe | Não há risco em usar, nem como reagir |
| Caçada Selvagem deixa o usuário imune durante toda a sequência | Impossível de punir |
| Atributos não têm teto entre jogadores | Quem treinou mais vence sem jogar melhor |
| Arco e besta não têm nada do mod | Lutar à distância é o vanilla |
| A animação só começa quando o servidor responde | Em servidor, o clique parece atrasado |
| Agilidade não acelera os golpes do mod | Atributo vale menos do que promete |

## 2. A regra central

- **Golpe leve** interrompe quem está carregando golpe forte ou habilidade.
- **Defesa** para golpes leves.
- **Golpe forte** quebra a defesa.
- **Parry** (defender no instante certo) vence qualquer golpe comum.
- **Esquiva** vence golpe forte e habilidade.
- **Finta** (soltar o golpe forte antes da hora) engana quem tenta o parry.

## 3. Atordoamento e combos

- Levar golpe **interrompe** o que você fazia: 6 ticks no leve, 12 no forte. Contra monstros comuns, 4 ticks em você, para
  um grupo não te travar. Chefes só atordoam quando a postura quebra.
- Cada acerto seguido vale menos: 100%, 90%, 80%, 70%, mínimo 60%. Depois do golpe final o alvo fica 10 ticks protegido.
- **Explosão** (escapar de combo): esquiva enquanto apanha. Custa muita estamina, empurra o outro, 1 vez a cada 20 s.
- O jogo guarda o próximo clique por 6 ticks, para o combo não "comer" comando.

| Sequência (E = esquerdo, F = segurar) | Resultado |
|---|---|
| E E E | Combo básico |
| E E F | Lançador: joga o alvo para cima, abre golpes no ar |
| E F | Investida curta que gasta a postura do alvo |
| Esquiva, depois E | Contra-ataque |
| Pulo, depois F | Golpe descendente |
| Agachado + F | Rasteira (pega quem está no chão defendendo) |
| Acerto, depois ' + número | Cancela o golpe em habilidade e estende o combo |

Cada arma com identidade: **punho** rápido e de combo longo; **espada** equilibrada, parry mais fácil; **machado** destrói
defesa; **maça** lenta, atordoa muito; **lança** alcance longo, fraca colada.

## 4. Defesa, quebra de guarda, parry e esquiva

**Postura** (barra nova, separada da estamina): só a defesa gasta. Volta sozinha fora da defesa.
- Defesa cobre só a frente; pelas costas passa.
- Zerou a postura: **guarda quebrada**, 30 ticks sem agir, levando +25% de dano.
- Golpe forte carregado até o fim fica **vermelho**: não dá para defender, só esquivar ou interromper.

**Parry**
- Janela de 5 ticks ao apertar a defesa (espada 6, maça 4).
- Só existe se você não defendeu nos últimos 12 ticks (acaba o parry por insistência).
- Acertou: atacante atordoado 14 ticks (dá para um golpe forte, não para matar) e sua postura volta um pouco.
- Flechas e projéteis: o parry **devolve**.

**Esquiva**

| | Hoje | Proposta |
|---|---|---|
| Invencibilidade | ticks 0 a 8 | ticks 2 a 7 |
| Custo | 20 | 25, e 50% mais caro se repetir em 3 s |
| Espera | 16 ticks | 16 ticks |
| Perfeita (primeiros ticks) | devolve 30, zera espera, atordoa | devolve 10 e abre contra-ataque com +25% |

## 5. À distância

- Arco e besta: dá para esquivar puxando a corda; **tiro perfeito** (soltar no instante do brilho) bate mais e gasta postura.
- Acerto na cabeça: +25%.
- Clique esquerdo com arco na mão: **chute** curto que abre distância.
- Tridente arremessado segue as mesmas regras.
- Defender flecha custa pouca postura; o parry devolve.
- Minerar, pescar, colher e comer continuam como hoje.

## 6. Habilidades

Toda habilidade passa a ter **preparo** (aviso visível), **efeito** e **recuperação**. Levar golpe no preparo cancela e
devolve metade da recarga. Não dá para usar atordoado nem defendendo. As supremas (3ª de cada raça) não são canceladas
por golpe leve, mas avisam mais tempo e podem ser esquivadas.

| Tipo | Preparo | Exemplos |
|---|---|---|
| Iniciar luta | 6 ticks | Bote, Investida de Chifres, Jato de Maré |
| Estender combo | 4 ticks | Garras Cruzadas, Rugido, Sobrecarga |
| Distância | 10 ticks | Canhão, Estrondo Sônico, Sopro |
| Fuga e apoio | 8 ticks | Segundo Fôlego, Salto Alado, Dreno |
| Suprema | 20 ticks | Orbital, Tsunami, Caçada, Erupção |

Ajustes específicos:
- **Caçada Selvagem:** sem imunidade; levar golpe forte interrompe.
- **Limite:** 12 s para 8 s; sem resistência.
- **Prisão de Bolha:** 3 s para 1,25 s; apertar esquiva várias vezes solta antes.
- **Dreno e Legião de Almas:** cura pela metade contra jogadores.
- Implantes do ciber-humano seguem as mesmas regras; a carga neural continua.

## 7. PvP

**Equilíbrio só entre as raças.** Nenhuma raça sai na frente: passivas, bônus de criação e habilidades têm o mesmo
"orçamento". **Equipamento, poderes e status pesam de verdade** na luta.

**Duelo pelo menu (M → Duelo):** escolhe o jogador, monta as regras e envia. O outro vê as regras antes de aceitar.

| Regra | Opções |
|---|---|
| Atributos | como estão · igualados |
| Equipamento | como está · igualado (armadura e dano padrão, sem tocar no inventário) |
| Poderes | tudo · sem supremas · nenhum |
| Cura | normal · desligada |
| Rounds | 1 · 3 · 5 |

Atalhos **Livre** e **Justo**. No duelo ninguém morre: a luta começa com contagem, vida e recargas cheias, e tem placar.

## 8. Sensação de jogo

- Animação e esquiva começam na hora no seu cliente; o servidor confirma.
- Pausa curtíssima no impacto, tremor leve de câmera (com opção para desligar).
- **Travar a mira** no R (livre hoje): a câmera segue o alvo, e aparece a postura dele.
- HUD: barra de postura, contador de combo, aviso de guarda quebrada e parry.
- Tudo com som, partículas e efeito visual próprio.
- **Boneco de treino** (`/ucdm treino`): para, defende, ataca ou faz parry, para testar sozinho.

## 9. Etapas (cada uma sai com jar, testes e commit)

- [x] **0.15.0 Base:** atordoamento real, comandos guardados, resposta imediata, correções da esquiva e do parry, boneco.
- [x] **0.16.0 Defesa:** postura, guarda quebrada, parry novo, esquiva nova, explosão, HUD.
- [x] **0.17.0 Combos:** sequências, identidade das armas, cancelar em habilidade, travar mira.
- [ ] **0.18.0 Distância:** arco, besta, tridente, chute, devolver projéteis.
- [ ] **0.19.0 Habilidades:** preparo, interrupção e rebalanceamento das 23.
- [ ] **0.20.0 PvP:** equilíbrio entre raças, duelo com regras pelo menu, ajuste final.

## 10. O que eu não consigo garantir sozinho

Testes automáticos conferem regras e números (inclusive entre dois jogadores simulados). Se está **divertido** e como fica
com atraso de internet, só jogando. Vale chamar alguém para duelar depois da 0.16.0 e da 0.19.0.
