# Correções — capa, equalizador e biblioteca

## Capa do álbum
- A consulta ao MediaStore agora recupera `ALBUM_ID`.
- O player envia a URI de artwork na metadata do Media3.
- Mini-player, lista da biblioteca e tela de reprodução exibem a capa quando disponível; caso contrário, usam ícone padrão.

## Equalizador
- Preset selecionado, bandas, graves, ambiência e estado ligado/desligado são persistidos em SharedPreferences.
- Ao sair e voltar à aba Áudio, a interface restaura os valores e destaca o preset selecionado.
- Os ajustes de áudio continuam sendo enviados ao serviço de reprodução.

## Biblioteca
- A lista descoberta é armazenada localmente em SharedPreferences.
- Na próxima abertura, a biblioteca em cache é apresentada sem exigir nova varredura manual.
- O botão Atualizar continua disponível para reler o MediaStore e atualizar a lista.

## Limitações
- A capa depende de o Android/MediaStore disponibilizar a arte do álbum. Arquivos sem arte usam o ícone padrão.
- O cache pode ficar desatualizado se músicas forem adicionadas/removidas fora do aplicativo; use Atualizar para sincronizar.
- Esta versão foi modificada no código-fonte, mas precisa passar pelo GitHub Actions para validar a compilação no ambiente Android.
