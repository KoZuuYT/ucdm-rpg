---
name: modelo-por-referencia
description: Padrão do usuário para criar, remasterizar ou texturizar modelos de Minecraft/Blockbench (chefes, mobs, armas, armaduras, blocos) a partir de model sheets ou imagens de referência, com ferramentas leves de medição, comparação e checagem. Use sempre que o usuário mandar uma referência/concept para virar modelo, pedir mudança em um modelo ou textura 3D, ou citar Blockbench, .bbmodel, model sheet, UV ou textura de entidade.
---

# Modelo por referência

Padrão aprovado pelo usuário no Clockwarden (v8). O registro de como se chegou nele está em
[historico.md](historico.md); os números da pintura estão em [pintura.md](pintura.md).

## O que o usuário quer (regras fixas)

1. **Cópia fiel**, não inspiração: silhueta, proporções, peças, detalhes e cores da sheet. Medir, nunca no olho.
2. **Cara de Minecraft**: blocos de quinas vivas como base. Mesh só onde a sheet tem inclinação real (pontas,
   chapas em ângulo, engrenagens). Planos para pena, crista, capa, tecido rasgado e fogo.
3. **1 texel por unidade em todas as faces.** 2x ficou "Hytale"; reduzir o modelo perde detalhe. Modelo grande;
   a escala se ajusta no jogo.
4. Proibido: arredondar, chanfrar em anel, voxelizar em excesso, mixels, z-fighting.
5. Textura **pintada**, legível e coesa: sem ruído, sem micro-variação de matiz aleatória, sem faces arrastadas.
6. Corrigir as incoerências de IA da sheet (ruído, assimetrias sem sentido) sem perder o desenho.
7. Desenho fino precisa ler em 1x; não pode virar pontilhado nem lembrar outro símbolo (um raio ramificado virou
   uma forma indesejada).

## Fluxo

Etapas pedidas pelo usuário: **planejar → modelar → perguntar o que mudar → texturizar**. Efeitos, partículas e
animações vêm depois, no código. Poderes que o chefe "puxa" entram no modelo em ossos próprios e escondíveis.

1. **Guardar as referências** em `referencias/<modelo>/` desta skill (pasta temporária some).
2. **Medir** antes de modelar (`ref.py`): caixas das vistas, `medidas.json`, grade, perfil de larguras, contornos,
   paleta. Conferir que frente, lado e costas têm a mesma escala.
3. **Planejar**: ossos, lista de peças com medidas, o que é bloco, mesh ou plano, segunda textura (fogo/emissivo).
4. **Gerar por script**, com as peças descritas em coordenadas da sheet (exemplo completo:
   `wildwonder-template-1.21.1/tools/angelfaker/`, o mais enxuto, sobre `scripts/gen/`). Nada de montar à mão no olho.
5. **Comparar em números** (`compare.py`): IoU por vista e as três piores faixas de altura. Referência de bom:
   frente ~0.78, lado ~0.82, costas ~0.89 (o Clockwarden aprovado). Corrigir a pior faixa e repetir.
6. **Checar** (`qa.py`): z-fighting 0, mixels 0%, UV fora 0, preto chapado 0%, ruído do atlas abaixo de ~3%.
7. **Olhar** no Blockbench uma imagem de quatro vistas e uma de recortes (`bb.py shots` / `close`).
8. **Entregar**: exportar, imagem antes/depois, dizer o que ainda difere e perguntar.

## Pipeline que funcionou nos três espíritos

1. Gerador por script (`tools/<modelo>/build.py`) com as peças medidas na sheet; base reaproveitável em
   `tools/errantspirit/build.py` (cubo girado em referencial próprio, barra entre dois pontos, cauda em tubo de
   mesh sem faces internas, atlas com borda). Ossos sem rotação; a pose fica nos cubos.
2. Correntes: elos 3D de 4 barras alternando 90 graus, em ossos articulados (`tools/cursedspirit/build.py: chain`).
3. **Pintura é um passo separado** sobre o `.bbmodel` salvo, na UV existente (`tools/cursedspirit/paint.py`), com
   rampa fina (`scripts/color.py`). Regras em [pintura.md](pintura.md).
4. **Edição do usuário é sagrada**: antes de repintar, comparar o PNG/projeto aberto com o que eu gerei; havendo
   diferença, guardar uma cópia, ler o que mudou (cores, onde, direção) e repintar só as peças pedidas.

## Ferramentas (`scripts/`, só numpy e PIL)

```
ref.py split|init|pixel|grid|profile|outline|palette   medir a sheet
bbmodel.py M.bbmodel --out v.png [--neutral]           vistas sem abrir o Blockbench
compare.py M.bbmodel medidas.json --out c.png          silhueta e cor contra a sheet
qa.py M.bbmodel                                        z-fighting, mixels, UV, ruído, azulado
bb.py diff|shots|close|export                          Blockbench aberto (MCP localhost:3000)
materials.py  solids.py  zfight.py                     paletas/tato, volume para AO, correção de coplanares
color.py                                               rampas com meio-tom (OKLab), fronteira orgânica, luz rebatida
gen/geom.py shapes.py core.py                          base para gerar um modelo novo: peças, pintura, atlas, envio
```

`medidas.json`: por vista, `box` (px), `axis_x` (eixo do personagem; no lado, z=0), `ground_y`, `ppu` (px por
unidade). Frente: unidade = `(px - axis_x)/ppu`, altura = `(ground_y - py)/ppu`; na frente, a direita do
personagem (+X) é a esquerda de quem olha.

## Economia de processamento

- Uma pergunta, um comando; `profile` e `outline` devolvem números, sem precisar abrir imagem.
- Iterar com `compare.py` e `qa.py` (segundos, sem Blockbench). Captura do Blockbench só quando os números passam.
- Juntar vistas em **uma** imagem; recortes só da parte que mudou; `bbmodel.py --scale` baixo no começo.
- Não repintar para mudar geometria, nem remodelar para mudar cor: geometria, materiais e pintura em arquivos
  separados.
- Sem subagentes, sem dependências pesadas.

## Antes de escrever por cima de qualquer coisa

- **Travar o envio na aba certa.** O usuário mantém várias abas e pode trocar durante o envio: peças do Angel Faker já
  caíram dentro do Clockwarden. Usar `gen/core.push` (confere o nome, volta para a aba depois da espera) e conferir
  nas contagens devolvidas que nada de outro modelo veio junto.
- **Sempre `bb.py diff` antes de substituir o projeto aberto.** O usuário edita à mão (removeu o `crest_spine`).
  Havendo diferença, parar, contar o que mudou e perguntar; depois levar a mudança dele para o gerador.
- Guardar a versão aprovada fora da pasta que o usuário arruma. Não recriar pastas que ele apagou.
- Avisar o que não foi testado. Mesh não desenha no GeckoLib: a entidade precisa de conversor e renderer próprios.
