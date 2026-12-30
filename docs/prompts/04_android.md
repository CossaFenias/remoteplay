# 04 · Reprodução Android

Atua como engenheiro Android. Lê README e docs/protocol/README.md. Integra o cliente real nas rotas da etapa 00. Com núcleo Rust partilhado, mantém uma ponte JNI pequena, com propriedade explícita dos buffers, libertação idempotente e erros tipados. Mantém rede e descodificação fora da thread da interface.

Valida primeiro o padrão animado. Configura MediaCodec para H.264 ou HEVC com saída para Surface. Verifica capacidades antes de selecionar o perfil. Preserva proporções, trata rotação e recriação da superfície e pede quadro-chave ao retomar. Limita a fila por tempo e descarta unidades incompletas. Para áudio, descodifica Opus, reproduz por AudioTrack e mede desvio entre som e imagem.

Mantém a preferência de qualidade entre sessões. Distingue na interface a preferência da qualidade efetivamente negociada quando o dispositivo não a suporta. Liga os hosts guardados à reconexão e à remoção. Faz o botão Voltar respeitar as rotas observadas.

Aceite — testa num Android real a passagem do padrão para o ambiente de trabalho, mudança de perfil, interrupção da rede, segundo plano, regresso e desconexão. Verifica que não há áudio residual, superfícies retidas ou sessões duplicadas.

## Android 5.0 ARMv7/ARM64 e seleção de monitor

Configura minSdk 21. Testa a ponte Rust, câmara, reprodução e multitoque em Android 5.0 ARMv7. Protege recursos de versões posteriores com verificação de API e implementa um caminho funcional na API 21.

Mostra nas definições da sessão os monitores autorizados e o ativo. Enquanto aguardas confirmação, indica a troca pendente. Ignora confirmações antigas, descarta vídeo da configuração anterior e adapta a Surface à nova proporção. Mantém os comandos ancorados ao ecrã Android. Se a origem desaparecer, limpa a imagem e apresenta as alternativas disponíveis. Integra o editor da etapa 05 sem reiniciar o descodificador.

## Compatibilidade e reprodução

Compila o núcleo exclusivamente no GitHub Actions para armv7-linux-androideabi e aarch64-linux-android. Gera dois APKs separados. Verifica JNI e dependências nativas em lib/armeabi-v7a no APK ARMv7 e lib/arm64-v8a no APK ARM64. Testa instalação, arranque e primeiro quadro em ambas as arquiteturas, incluindo API 21. Mede a capacidade real por codec, resolução e FPS. Oferece um perfil inferior compatível quando necessário.

Permite selecionar uma janela ou monitor e sincroniza a seleção com o PC. Oferece manter proporção com barras por defeito, esticar e preencher com corte central. Sem zoom. Ajusta o mapeamento do rato às barras, escala e recorte.

O volume do Android controla apenas a reprodução local. Permite áudio em segundo plano, desativado por defeito. Numa chamada, pausa vídeo e áudio, neutraliza comandos e retoma após o fim se a sessão continuar válida. Respeita pausas manuais e a preferência de segundo plano.

## Privacidade e interrupções

Oferece PIN local ou biometria opcional quando suportada, com alternativa por PIN. Ao bloquear o Android suspende vídeo e comandos. Mantém áudio apenas quando autorizado e ativado em segundo plano. Durante reconexão, desfoca o último quadro, mostra segundos restantes e Cancelar. Limpa o quadro ao bloquear, perder acesso à imagem ou terminar. Apresenta o diagnóstico e as opções de transporte da etapa 02.

Disponibiliza histórico local conforme a etapa 03 e limpeza seletiva de preferências, dispositivos, layouts, registos e histórico. Explica o alcance de cada opção. Confirma que as restantes categorias permanecem intactas.

## Orientação e navegação (118–125)

Adapta menus a retrato e paisagem. Durante a sessão usa paisagem nas duas orientações, inclusive rotação de 180°. Aplica o layout de tablet do Figma. Permite vídeo de margem a margem, com menus e comandos dentro das áreas seguras. Usa modo imersivo apenas durante a transmissão. Recalcula coordenadas e neutraliza gestos em curso ao rodar.

Voltar a partir do vídeo abre o menu de sessão com opção Desligar. Home mantém a sessão e suspende o vídeo, neutraliza entradas e respeita o áudio em segundo plano. Não implementes Picture-in-Picture.

## Primeiro acesso e ligação rápida (126–131)

Mostra o logótipo durante a inicialização sem impor espera adicional. Na primeira utilização oferece tutorial ignorável sobre instalação do servidor, QR, USB/ADB, comandos, edição de layouts e diagnóstico de problemas frequentes. Mantém o conteúdo disponível offline.

Com PCs guardados destaca o último utilizado no ecrã inicial sem alterar a hierarquia principal do Figma. Mostra ligação rápida quando disponível e aguarda ação do utilizador. Respeita a política de confirmação do servidor. Oferece resumo configurável e ignorável antes de transmitir com PC, transporte, latência medida, qualidade, origem, áudio, layout, modo e ação para iniciar.

## Sessão (132–139)

Restaura o último modo, começando em Gamepad na primeira sessão se autorizado. Abre as definições pela engrenagem ou gesto opcional configurável. Segue a interação do Figma. Mantém vídeo e áudio ao abrir o menu, neutraliza os comandos e respeita pausas do anfitrião. Se o anfitrião pausar, substitui a imagem pelo aviso localizado da etapa 03.

## HUD e diagnóstico (141–163)

Implementa o HUD da etapa 00 com dados da etapa 01. Guarda visibilidade, posição, estilo e intervalo. Permite ocultá-lo independentemente dos comandos. Mostra um aviso discreto quando houver problemas de ligação mesmo com o HUD oculto. Sem HUD expandido. No diagnóstico separado, segue a exportação e retenção da etapa 03. Verifica rapidamente codecs, perfis, memória, áudio e multitoque no arranque. Disponibiliza teste completo opcional, incluindo toque de teste com resposta visual no PC.

## Dispositivos modestos (164–172)

Ativa automaticamente o modo leve quando as medições indicarem recursos insuficientes. Reduz animações, frequência das métricas, alocações e consumo de memória. Simplifica os comandos e desativa sombras e desfoques dispendiosos. Na reconexão usa fundo opaco se o desfoque estiver desativado. Preserva as preferências para restauro. Se faltar descodificação por hardware, tenta software a resolução reduzida, com aviso. Regista consumo de memória no Galaxy A03 Core antes de fixar limites.

## Energia e temperatura (173–184)

Mantém o ecrã ligado durante a transmissão em primeiro plano. Oferece barra de brilho específica da janela sem alterar o brilho global. Liberta ambos os ajustes ao sair. Mostra percentagem, carregamento, duração e variação estimada de bateria quando disponíveis. Distingue períodos em carga.

Permite ajustar avisos inicialmente aos 20% e 10%. Oferece ativar poupança, limitando a 30 FPS e reduzindo resolução, bitrate, efeitos e atualização das métricas. Torna configurável o comportamento ao ligar carregador ou USB. Mantém a proteção térmica ativa em qualquer caso.

Monitoriza os sinais térmicos disponíveis por versão Android. Apresenta apenas a temperatura da bateria em °C quando disponível. Não a uses como temperatura do processador ou prova de estado crítico. Em aquecimento significativo, apenas avisa. Quando o sistema indicar estado crítico, pausa automaticamente vídeo, áudio e comandos até recuperação. Retoma gradualmente conforme a etapa 01. Regista capacidades ausentes em dispositivos antigos.

## Segundo plano (185–190)

Oferece duração configurável de manutenção da sessão em segundo plano, independente da janela de reconexão. Ao expirar encerra a sessão. Com áudio em segundo plano ativo mostra notificação persistente com identificação do PC e ações Voltar, Pausar áudio, Silenciar e Desligar. Não cries um modo autónomo de transmissão exclusivamente de áudio.

Distingue remoção explícita dos recentes (terminar e libertar recursos) de encerramento por falta de memória (admitir reconexão por 30 s). Se a plataforma não comunicar o motivo, documenta a limitação e garante limpeza no servidor por tempo limite.

## Fronteira Android (204–208, 214–216)

Fixa versões de Compose compatíveis com API 21. Usa Kotlin para interface, navegação, MediaCodec, AudioTrack, toque e integração com serviços e ciclo de vida. Mantém ainda notificações, preferências locais, gestão térmica e bateria em Kotlin. Rust conserva protocolo, transporte, emparelhamento, política de sessão e comandos lógicos. Usa JNI direto nos caminhos críticos e abstrações tipadas para restantes operações. Evita duplicar as regras do núcleo. Reproduz Opus estéreo a 48 kHz e 128 kbps com buffer adaptativo ao jitter. Mede perdas, atrasos e sincronização. Adia o suporte a emulador x86_64 para uma versão posterior.

## Contrato de execução

**Objetivo** — Reproduzir a sessão e gerir o ciclo de vida Android.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M0.2](tasks/M0.2.md), [M1.2](tasks/M1.2.md), [M3.1](tasks/M3.1.md), [M4.1](tasks/M4.1.md), [M9.1](tasks/M9.1.md), [M9.2](tasks/M9.2.md), [M10.1](tasks/M10.1.md), [M10.2](tasks/M10.2.md), [M11.1](tasks/M11.1.md), [M11.2](tasks/M11.2.md).

**Ficheiros a criar ou modificar** — crates/android-jni/, apps/android/, assets/translations/, crates/{capture,video,platform-windows}/, crates/audio/, apps/, crates/{core,video}/, crates/capture/, crates/diagnostics/, benchmarks/, crates/core/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
