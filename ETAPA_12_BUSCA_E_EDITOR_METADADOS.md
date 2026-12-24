# Etapa 12 — Busca na tela Listas e editor de metadados

## Busca de músicas
- Campo de busca persistente ao alternar abas.
- Pesquisa instantânea por título, artista ou álbum.
- Busca combinada com os filtros de artista, álbum e ano.
- Limpeza da busca pelo ícone do campo ou pelo botão Limpar filtros.
- Os resultados podem ser reproduzidos ou usados na criação de playlists.

## Editor de metadados
- A lista de músicas apresenta ação para editar título, artista, álbum e ano.
- A atualização é solicitada ao MediaStore do Android e a biblioteca é reconsultada após sucesso.
- A gravação depende das permissões e das regras do provedor de mídia/versão do Android.

## Limitação importante
Esta etapa edita os metadados indexados pelo MediaStore. Ela ainda não é um gravador binário universal de tags ID3/Vorbis/FLAC e não altera diretamente os bytes dos arquivos. Capas incorporadas e gênero ficam para uma etapa específica, com suporte por formato e autorização de escrita apropriada.

Versão do aplicativo: 1.5.0 (versionCode 8).
