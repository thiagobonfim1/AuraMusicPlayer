# AURA Music Player — Editor de tags (1.5.2)

O editor grava os metadados no arquivo de áudio, em vez de alterar apenas os campos exibidos pelo MediaStore.

## Campos
- Título, artista, álbum e ano
- Gênero, número da faixa e número do disco
- Compositor, comentário e letra incorporada

## Formatos
A integração usa jaudiotagger 3.0.1 para MP3/ID3, FLAC/Vorbis Comments, OGG e MP4/M4A. A disponibilidade de cada campo pode variar conforme o formato e o tipo de tag.

## Armazenamento e permissões
O arquivo é copiado para o cache privado, editado e gravado de volta no URI original. Em versões recentes do Android, o usuário precisa autorizar a gravação. Campos adicionais vazios são ignorados para preservar valores preexistentes.

## Limitação conhecida
A seleção e gravação de capa incorporada não fazem parte desta versão. Arquivos protegidos, provedores que não permitem escrita ou tags/formats não suportados retornam erro ao usuário.


## Correção 13.3 — Editor de capa incorporada
O editor agora permite selecionar uma imagem pelo seletor de documentos do Android e gravá-la como capa incorporada nas tags do áudio. A implementação usa `AndroidArtwork` e dados binários, evitando a dependência de `javax.imageio` no Android. A seleção de imagem é opcional: sem escolher uma nova capa, a imagem existente é preservada.
