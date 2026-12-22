# Etapa 6 — Letras sincronizadas

- Nova aba **Letras** no aplicativo.
- Seleção de arquivos `.lrc` pelo seletor de documentos do Android (sem permissão ampla de armazenamento).
- Parser LRC com timestamps simples, centésimos/milésimos e múltiplos timestamps na mesma linha.
- Destaque da linha correspondente à posição atual reportada pelo player.
- Testes unitários para ordenação, precisão temporal e timestamps múltiplos.

## Como usar
1. Abra a aba Letras.
2. Toque em **Selecionar arquivo .LRC** e escolha a letra correspondente à música.
3. Inicie a música. A linha atual será destacada conforme a posição de reprodução.

A associação do arquivo LRC é manual nesta etapa. A busca automática de letras e o ajuste fino de sincronização serão etapas posteriores.
