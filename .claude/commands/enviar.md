---
description: Envia sua contribuição para o projeto principal (pull request)
argument-hint: [nome curto da ideia]
---
Envie o trabalho atual como pull request para KoZuuYT/ucdm-rpg. Nome da ideia: $ARGUMENTS

1. Leia o CLAUDE.md, "Fluxo do colaborador". Se estiver no `main`, crie o branch `ideia/<nome-curto>`.
2. Garanta que `mod_version`, CHANGELOG.md e LOGS.md não mudaram; se mudaram, passe o texto para a nota e desfaça
   só essas partes. Crie ou complete `mudancas/<nome-curto>.md`.
3. Traga o `main` mais novo do projeto principal para o branch e resolva conflitos preservando os dois lados.
4. Rode `tools/dev-scripts/test.ps1`. Se falhar, conserte antes de enviar.
5. Confira o que vai no envio (`git status`, `git diff --stat`): nada de `run/`, jar, senha, arquivo pessoal ou
   material de terceiros.
6. Mostre à pessoa o resumo e os arquivos, e só depois do "ok" dela faça commit, push para o fork e
   `gh pr create --repo KoZuuYT/ucdm-rpg`. Responda com o link.
