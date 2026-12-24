# Etapa 11 — Biblioteca inteligente e playlists (1.4.0)

## Biblioteca e filtros combinados
- A tela Listas contém a seleção da biblioteca por artista, álbum e ano.
- Os filtros são cumulativos (AND): artista + álbum + ano.
- A seleção filtrada pode ser salva como uma playlist local.
- O ano é obtido do MediaStore quando disponível (Android 10/API 29 ou superior). Em versões anteriores, o campo pode ficar indisponível/sem informação.

## Playlists
- Playlists salvas localmente em JSON via SharedPreferences.
- Criar playlist com as faixas resultantes dos filtros.
- Reproduzir uma playlist substituindo a fila atual.
- Excluir playlist.
- Adicionar uma playlist à fila atual pelo botão de playlist na tela Fila.

## Importação, exportação e compartilhamento
- Importa e exporta M3U/M3U8 (UTF-8), com `#EXTM3U`, `#PLAYLIST`, `#EXTINF` e metadados auxiliares AURA.
- Exportação usa caminho do arquivo quando o MediaStore fornece um; caso contrário, usa URI de conteúdo.
- O arquivo exportado pode ser compartilhado pelo seletor nativo do Android (mensageiros, e-mail, Bluetooth e apps compatíveis).
- Ao importar em outro aparelho, o AURA tenta localizar as faixas por URI/caminho e depois por título, artista e álbum. Faixas não encontradas são reportadas; a playlist é importada com as faixas resolvidas.

## Limitações conhecidas
- M3U/M3U8 compartilha a lista e referências às faixas, não os arquivos de áudio protegidos por direitos autorais.
- Caminhos e IDs do MediaStore variam entre aparelhos. Para compartilhamento entre usuários/dispositivos, a correspondência por metadados é usada como alternativa; nomes de arquivos duplicados ou tags incompletas podem exigir correção manual.
- O campo de ano depende dos metadados disponibilizados pelo Android/MediaStore.
- O envio depende dos aplicativos instalados no aparelho e do destino escolhido pelo usuário.

## Validação
- Validar `testDebugUnitTest` e `assembleDebug` no GitHub Actions ou Android Studio.
- Testar filtros cumulativos com coleções contendo artistas, álbuns e anos diferentes.
- Exportar uma playlist, enviar para outro aparelho, importar e conferir a quantidade de faixas localizadas.
- Confirmar que adicionar uma playlist à fila preserva as músicas que já estavam na fila.
