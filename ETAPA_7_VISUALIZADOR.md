# Etapa 7 — Visualizador musical em tempo real

## Implementado nesta revisão
- Visualizador real conectado ao ID da sessão de áudio publicada pelo `AuraPlaybackService`.
- Modo Espectro com 40 barras calculadas a partir dos dados FFT recebidos pelo Android `Visualizer`.
- Modo Onda com amostras de waveform capturadas durante a reprodução.
- Captura ativada somente com faixa em reprodução e permissão concedida.
- Pedido de `RECORD_AUDIO` somente quando o usuário abre a aba Áudio; a permissão é exigida pela API Android Visualizer para proteger dados de áudio. O app usa a API para visualizar a sessão de reprodução, não para gravar áudio do microfone.
- Liberação do listener e do objeto `Visualizer` ao sair da tela, pausar/trocar a sessão ou encerrar a composição.
- Mensagens de estado para ausência de sessão, reprodução pausada, permissão negada e indisponibilidade do efeito no aparelho.
- Correção adicional no equalizador: bandas, graves, espacialidade e estado ligado/desligado são reaplicados quando o ExoPlayer troca a sessão de áudio.
- Liberação do ExoPlayer no encerramento do serviço mesmo se a sessão MediaLibrary não tiver sido criada.

## Limitações conhecidas
- O Android/fabricante pode bloquear ou limitar o efeito `Visualizer`; nesses aparelhos a tela informa que a captura está indisponível.
- O modo Onda mostra amostras recebidas em tempo real, não uma análise pré-calculada de todo o arquivo.
- A captura é parcial e de baixa qualidade por definição da API Android; não é medição acústica nem gravação de áudio.
- As letras LRC continuam em arquivo separado e a seleção manual permanece igual à Etapa 6.

## Validação
O código foi revisado estaticamente e o pacote foi conferido. Esta sessão não dispõe de um Android SDK/Gradle executável para confirmar compilação real. A validação final deve ocorrer no GitHub Actions com `testDebugUnitTest` e `assembleDebug`, seguida de teste em aparelho físico.

## Revisão visual da Etapa 7

A tela da aba **Áudio** foi reorganizada: o visualizador agora aparece imediatamente no topo, antes dos controles do equalizador, com um painel de 250 dp e título próprio. Os modos **Espectro** e **Onda** ficam dentro do painel. Abaixo, o equalizador continua disponível.

O painel também diferencia três situações: falta de permissão/sessão, conexão aguardando amostras e recebimento efetivo de dados FFT/waveform. Isso evita mostrar “conectado” como se a captura já estivesse comprovadamente recebendo sinal.

Para validar no aparelho: abra Áudio, conceda a permissão solicitada, inicie uma música e confirme que as barras ou a onda se movimentam. Se aparecer “aguardando amostras” ou “indisponível”, o aparelho/ROM ou a rota de áudio não está fornecendo captura à API Visualizer; nesse caso é necessário validar o dispositivo e considerar uma estratégia alternativa de visualização.
