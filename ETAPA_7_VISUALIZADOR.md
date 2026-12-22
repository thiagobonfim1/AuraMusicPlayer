# Etapa 7 — Visualizador musical em tempo real

## Implementado
- Captura de áudio da sessão ativa usando Android `Visualizer`.
- Espectro de 48 barras baseado nos dados FFT capturados.
- Modo Waveform baseado nos dados de forma de onda capturados em tempo real.
- Ativação vinculada à sessão de áudio e ao estado de reprodução.
- Liberação do recurso ao trocar/encerrar a sessão para evitar vazamentos.
- Permissão `MODIFY_AUDIO_SETTINGS` declarada.

## Limitações conhecidas
- O Android/fabricante pode bloquear ou limitar a captura do `Visualizer`; nesses aparelhos o visualizador pode não apresentar dados.
- O modo Waveform desta etapa é a forma de onda capturada em tempo real, não uma análise pré-calculada de todo o arquivo.
- O `Visualizer` fornece uma visualização aproximada do áudio e não deve ser usado para medição acústica.
- As letras LRC continuam em arquivo separado e a seleção manual permanece igual à Etapa 6.

## Validação
A compilação deve ser executada no GitHub Actions (`testDebugUnitTest` e `assembleDebug`). Ainda não há confirmação de build Android neste pacote.
