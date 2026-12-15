# UCDM RPG — instruções para o Claude Code

Mod de RPG para Minecraft 26.3 (Fabric, Java 25, nomes oficiais do jogo), com GeckoLib.
Quem pede costuma ser leigo em programação: **faça, não ensine**. Responda em português simples.

## Antes de mexer

1. Leia [LOGS.md](LOGS.md) (onde o projeto parou e as armadilhas do 26.3).
2. Descubra o seu papel: `git remote -v` e `gh api user --jq .login`.
   - Conta `KoZuuYT` = **dono**. Segue "Fluxo do dono".
   - Qualquer outra = **colaborador**. Segue "Fluxo do colaborador". Na dúvida, é colaborador.

## Preparar a máquina (primeira vez)

Windows: `winget install Git.Git GitHub.cli EclipseAdoptium.Temurin.25.JDK Python.Python.3.13` (só o que faltar),
depois `gh auth login` (quem faz o login é a pessoa, no navegador). Primeiro build:

```
powershell -NoProfile -ExecutionPolicy Bypass -File tools/dev-scripts/gw.ps1 build
```

Demora na primeira vez (baixa o Minecraft). No Linux/macOS use `./gradlew build` com o JDK 25.

## Comandos

| Para | Comando (PowerShell, na raiz) |
|---|---|
| Compilar rápido | `tools/dev-scripts/gw.ps1 compileClientJava` |
| Testes automáticos | `tools/dev-scripts/test.ps1` |
| Jogo de desenvolvimento | `tools/dev-scripts/gw.ps1 runClient` |
| Jar pronto | `build-and-export.ps1` (sai em `export/`, ou na pasta configurada) |
| Prints automáticos | `$env:WW_MENU_CAPTURE='1'; tools/dev-scripts/client-check.ps1 -Seconds 45 -Window 1600x900` |

Os scripts `status.ps1` e `notify.ps1` (painel de progresso) são opcionais.

## Onde fica cada coisa

- `src/main/java/kmod/com/ucdmrpg/` regras e servidor · `src/client/java/.../client/` telas, HUD, efeitos ·
  `src/gametest/` testes · `src/*/resources/assets/ucdmrpg/` texturas, idiomas, shaders.
- Mapa detalhado por sistema: seções do LOGS.md.

## Padrões do projeto

- Interface nova segue [ESTILO_UI.md](ESTILO_UI.md) e usa `client/ui/UiKit`.
- Tudo novo tem som, partículas e efeito visual, em estilo semi-vanilla, com animação suave.
- Lógica no servidor, efeitos no cliente via pacotes (tem que funcionar em multiplayer).
- O mod adiciona ao Minecraft; não quebra o que é vanilla (minerar, pescar, colher, interagir).
- Textos em `lang/pt_br.json` **e** `en_us.json`.
- Mecânica nova ganha gametest em `src/gametest` (registrar em `src/gametest/resources/fabric.mod.json`).
- Arte é do dono: o que você gerar é provisório; não redesenhe a arte que já existe sem pedido.
- Nunca copie textura, som ou código do Minecraft ou de outros mods para o repositório (ele é público).

## Fluxo do colaborador

1. Comece atualizado: comando `/atualizar`.
2. Trabalhe em um branch próprio (`ideia/<nome-curto>`), nunca direto no `main`.
3. **Não** mude `mod_version`, `CHANGELOG.md` nem `LOGS.md` (evita conflito na hora de juntar).
   Escreva o que mudou em `mudancas/<nome-curto>.md` (modelo em [mudancas/README.md](mudancas/README.md)).
4. Rode os testes e envie com o comando `/enviar` (abre um pull request para o projeto principal).

## Fluxo do dono

- Para trazer o trabalho de outra pessoa: `/juntar`.
- Mudança própria: subir versão com `tools/dev-scripts/bump.py`, testar, exportar, commit e push
  (`tools/dev-scripts/release.ps1 "UCDM RPG X.Y.Z - resumo"`). A pasta de exportação guarda **todas** as versões:
  nunca apagar nem substituir jar antigo.
