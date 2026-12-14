# UCDM RPG — Log de Desenvolvimento

Arquivo de continuidade: **onde o desenvolvimento parou** e como continuar (vale para qualquer conta ou sessão do Claude).
Leia este arquivo primeiro em toda sessão nova. Histórico para o jogador: [CHANGELOG.md](CHANGELOG.md).

## Status atual

| Item | Valor |
|---|---|
| Versão atual | **0.1.1** (exportada em 2026-12-14) |
| Mod id | `ucdmrpg` |
| Minecraft / Loader | 26.3 / Fabric Loader 0.20.1, Fabric API 0.169.4+26.3, GeckoLib 5.5.7 (Java 25) |
| Gametests | 3 passando |
| Pendências abertas | Efeitos do título, abertura e telas de opções |

## Pastas

- Template (código, onde o Claude trabalha): `D:\usuario alternativo\Documents\Assets Mods Minecraft\ucdmrpg-template-26.3`
- Pasta do mod (do usuário: libs exportadas, assets, organização própria): `D:\usuario alternativo\Documents\Assets Mods Minecraft\UCDM RPG`
  - Neste projeto o usuário pediu que planejamento e assets também fiquem lá: `planejamento\GDD.md` (documento de design, seguir) e `assets\`.
  - O que o usuário puser em `assets\` é só leitura.

## Fluxo de trabalho (skill `mod-workflow`)

Cada mudança: subir `mod_version` → gametests (`tools/dev-scripts/test.ps1`) → `build-and-export.ps1` → CHANGELOG + este LOGS → commit + push.
Pedidos grandes: uma versão de patch (jar + commit) por etapa importante.

## Onde paramos

- (2026-12-13) 0.1.0: esqueleto Fabric pronto (sem conteúdo de jogo). Cliente de dev abriu sem crash; 2 gametests passam.
- Próximo passo: respostas do usuário sobre o UCDM e aprovação das etapas do GDD; depois a Etapa 1 (status, nível, pontos, tela).

## Código

- `src/main/java/kmod/com/ucdmrpg/` (comum e servidor), `src/client/java/.../client/` (telas, HUD, render), `src/gametest/` (testes).
- Comandos: `tools/dev-scripts/test.ps1`, `build-and-export.ps1`, `tools/dev-scripts/client-check.ps1`, `tools/dev-scripts/release.ps1`.
- Modelagem e textura: `tools/model/GUIA.md` (skill `modelo-por-referencia`); pixel art 16x16: skill `minecraft-16x-pixel-art`.
- Perfil no CurseForge: "UCDM RPG" (26.3, fabric-0.20.1), o CurseForge instala o Fabric API sozinho (não copiar outro); o GeckoLib foi copiado para `mods` à mão; o export troca só o jar do mod. Ao subir versão do Fabric API/GeckoLib, trocar lá também.

- (2026-12-13) Painel de progresso e aviso de fim com tema de Minecraft (ferramenta, não muda o jar): `tools/dev-scripts/hud/`
  (`hud.cs` lógica, `scene.cs` cenário/animações, `art/` texturas vanilla + 3 personagens do usuário). Mesma cópia na skill
  `mod-workflow`; os outros mods ainda têm o painel antigo.

## Armadilhas técnicas deste projeto

- O fluxo da skill é de NeoForge 1.21.1; aqui é Fabric: gametest é `runGameTest` (o `build` já roda), logs dos testes em `build/run/gameTest/logs`.
- Gradle/Loom precisa rodar no JDK 25 (`Use-Jdk21` em `project.ps1` já aponta para ele, apesar do nome) e com `GRADLE_USER_HOME=D:\gradle-home` (acento no usuário).
- Sem mapeamentos: 26.3 usa os nomes oficiais (`Identifier`, não `ResourceLocation`). Yarn não existe para 26.x.
- `bbmodel_to_java.py`, `bb_to_geo.py` etc. vieram dos mods NeoForge: conferir a saída antes de usar no Fabric.
