# NexaBoost e NexaSaver

NexaBoost aplica limites de memória e concorrência ao carregador de imagens compartilhado pelo aplicativo. O Coil respeita os cabeçalhos HTTP. O cache de disco fica dentro do diretório de cache privado do Android e pode ser apagado em Preferências.

| Recurso | Padrão | Android com pouca RAM |
| --- | --- | --- |
| Cache de imagens decodificadas | menor entre 1/8 do heap e 24 MiB | menor entre 1/12 do heap e 12 MiB |
| Disco para imagens | 48 MiB | 24 MiB |
| Solicitações assíncronas de imagem em paralelo | 4 | 2 |
| Decodificações BitmapFactory em paralelo | 2 | 1 |

O Android informa se o dispositivo tem pouca RAM por `ActivityManager.isLowRamDevice`. Esses limites abrangem apenas as operações indicadas na tabela. A memória do WebView, as imagens em exibição e os buffers de vídeo também contam no consumo total. O player oficial controla a qualidade do vídeo. NexaSaver reduz o tamanho das miniaturas, limita a paginação automática e desliga efeitos visuais e reprodução automática.

## Perfil de inicialização

O arquivo [baseline-prof.txt](app/src/main/baseline-prof.txt) contém regras manuais para a inicialização e para o catálogo. O AGP compila essas regras juntamente com perfis das bibliotecas. O R8 pode eliminar ou incorporar métodos. Confira o artefato final com o comando abaixo.

```sh
unzip -l NexaVideo-v1.0.0.apk | grep 'assets/dexopt/baseline.prof'
```

A presença do perfil no APK não quantifica os ganhos. Para recalibrar, capture uma jornada com [BaselineProfileRule](https://developer.android.com/topic/performance/baselineprofiles/create-baselineprofile), revise os métodos e compare builds em condições iguais com [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview). Use compilação parcial com o perfil e repita sem pré-compilação.

## Validação no Galaxy A32 4G

Este é um roteiro de medição. A meta de 60 FPS ainda exige medições no dispositivo. Use Android 13 com depuração USB autorizada e Android Platform Tools, APK de lançamento e credenciais configuradas. Registre o modelo exato, versão do WebView, frequência da tela, tipo de rede e temperatura inicial. Para comparar modos, mantenha conteúdo, brilho e rede iguais. Evite gravar a tela durante a execução.

1. Instale o APK, inicie o app e espere concluir a configuração inicial. Execute pelo menos dez inicializações com processo encerrado por cenário. Registre a mediana e o percentil 90 de TotalTime. Esse valor mede o primeiro quadro. Cronometre separadamente a chegada do primeiro cartão utilizável.
2. Zere as estatísticas de renderização. Role três páginas do início, faça uma pesquisa e volte. Grave o relatório antes de iniciar um player.
3. Abra e feche o player dez vezes. Percorra vinte vídeos curtos. Compare a memória antes da reprodução, durante e sessenta segundos após voltar ao início. Observe PSS, heap nativo e processos WebView. Verifique se o consumo estabiliza.
4. Repita com NexaSaver ativado. Compare bytes recebidos e atividade da CPU por UID em um intervalo fixo. Faça outra passagem em 4G, interrompa a conexão durante a busca e confirme que a tela permite tentar novamente.

```sh
adb shell getprop ro.product.model
adb shell getprop ro.build.version.release
adb shell dumpsys webviewupdate
adb shell am start -S -W -n app.nexavideo/.MainActivity
adb shell dumpsys gfxinfo app.nexavideo reset
# Após executar o percurso de rolagem
adb shell dumpsys gfxinfo app.nexavideo framestats > frames.txt
adb shell dumpsys meminfo app.nexavideo > antes.txt
# Durante a reprodução
adb shell dumpsys meminfo app.nexavideo > durante.txt
# Após voltar e aguardar 60 segundos
adb shell dumpsys meminfo app.nexavideo > depois.txt
adb shell dumpsys batterystats app.nexavideo > energia.txt
```

Para avaliar quadros atrasados use o FrameTimeline no Perfetto. O orçamento para uma tela a 60 Hz é cerca de 16,7 ms por quadro. Analise separadamente rolagem, transições e decodificação do player. As estatísticas de energia podem ser cumulativas. Compare diferenças entre leituras antes e depois de cada percurso. Mantenha os relatórios de diagnóstico locais, pois podem conter identificadores do aparelho e informações da conta.
