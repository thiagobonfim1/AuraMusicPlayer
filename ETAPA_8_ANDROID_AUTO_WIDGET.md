# Etapa 8 — Android Auto e widget funcional

## O que foi implementado

### Catálogo de mídia para Android Auto
- `AuraLibraryCallback` implementa a árvore de navegação do `MediaLibraryService`.
- Raiz com **Todas as músicas** e **Artistas**.
- Navegação por artista e listagem de faixas reproduzíveis.
- Pesquisa por título, artista e álbum.
- Paginação defensiva para listas grandes ou parâmetros extremos.
- Itens retornam `mediaId`, URI, metadados e sinalizadores `isBrowsable` / `isPlayable`.
- O serviço usa primeiro o cache local e atualiza a biblioteca em segundo plano quando a permissão de áudio está concedida.
- Ao terminar a atualização, notifica os clientes MediaBrowser de que a árvore mudou.

### Declaração de compatibilidade
- Adicionado `com.google.android.gms.car.application` no Manifest.
- Adicionado `res/xml/automotive_app_desc.xml` com `uses name="media"`.
- Mantido `MediaLibraryService` como serviço exportado para descoberta por clientes de mídia.

### Widget de tela inicial
- Exibe título e artista atuais.
- Botões reais para faixa anterior, reproduzir/pausar e próxima faixa.
- Ícone alterna entre play e pause conforme estado do ExoPlayer.
- Ações são encaminhadas ao serviço de reprodução.

## Limitações conhecidas
- O catálogo do Android Auto depende de o usuário conceder acesso à biblioteca de áudio e de haver músicas indexadas pelo MediaStore.
- Esta etapa implementa o protocolo de mídia e o catálogo, mas não inclui a Car App Library nem uma interface própria baseada em templates.
- A disponibilidade do app na tela do Android Auto depende também das regras de qualidade, compatibilidade e aprovação da plataforma.
- O widget controla a fila que já está carregada no player. Se não houver faixa/fila carregada, os comandos anterior/próxima não têm conteúdo para avançar.
- A varredura de biblioteca é executada em segundo plano quando o serviço inicia; não é feita dentro dos callbacks de navegação.

## Testes obrigatórios
1. Executar `testDebugUnitTest` e `assembleDebug` no GitHub Actions.
2. Instalar o APK em um telefone com Android Auto.
3. Conceder permissão de música e executar uma varredura da biblioteca no AURA.
4. Conectar ao Android Auto e verificar se AURA aparece na lista de apps de mídia.
5. Abrir **Todas as músicas**, iniciar uma faixa e testar anterior/próxima/pausar.
6. Abrir **Artistas** e entrar em um artista com músicas.
7. Adicionar o widget à tela inicial e validar os três botões com uma fila carregada.
8. Repetir o teste em multimídia automotiva compatível, se disponível.

## Próxima etapa sugerida
Etapa 9: persistência de fila e favoritos, histórico de reprodução, retomada após reinicialização e sincronização robusta do estado entre app, notificação, Android Auto e widget.
