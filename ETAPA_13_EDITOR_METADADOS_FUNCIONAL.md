# Etapa 13 — Editor de metadados funcional

## O que foi corrigido
O editor anterior tentava atualizar o registro do MediaStore diretamente e interpretava a ausência de linhas atualizadas como falha. Em versões recentes do Android, arquivos de áudio podem exigir autorização explícita do usuário para escrita. Sem esse fluxo, o botão Salvar podia falhar mesmo com os campos preenchidos.

## Novo fluxo por versão do Android
- **Android 11 ou superior (API 30+):** o AURA solicita autorização usando `MediaStore.createWriteRequest`. Após o usuário confirmar na interface do sistema, a gravação é repetida.
- **Android 10 (API 29):** quando o provedor lança `RecoverableSecurityException`, o AURA abre a ação de autorização oferecida pelo próprio Android e tenta novamente após a confirmação.
- **Android 8 e 9 (API 26–28):** o aplicativo solicita a permissão de escrita no armazenamento em tempo de execução, quando ainda não foi concedida.

## Campos editáveis
- Título
- Artista
- Álbum
- Ano

Após uma gravação bem-sucedida, a biblioteca é lida novamente para atualizar os nomes exibidos nos filtros e nas listas.

## Como testar no aparelho
1. Instale o APK de debug gerado pelo Android Studio ou GitHub Actions.
2. Abra **Listas**, localize uma faixa e toque no ícone de lápis.
3. Altere o título ou artista e toque em **Salvar**.
4. Se o Android exibir uma tela de autorização, confirme a alteração.
5. Aguarde a atualização da biblioteca e confirme o novo valor na lista e nos filtros.
6. Repita o teste negando a autorização para conferir a mensagem de recusa.

## Limitações
Esta etapa altera os campos de metadados indexados pelo MediaStore. O comportamento final ainda depende do provedor de mídia e do tipo/localização do arquivo. Não é um editor binário universal de tags ID3, Vorbis/FLAC ou MP4, e não altera capas incorporadas. Arquivos em provedores externos, cartões SD com restrições ou locais sem suporte de escrita podem continuar sem edição.
