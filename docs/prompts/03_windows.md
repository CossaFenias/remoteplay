# 03 · Transmissão Windows

Atua como engenheiro de vídeo em Rust. Lê o README e o contrato de sessão. Substitui o adaptador simulado do servidor. Primeiro transmite um padrão animado com contador. Isola a captura real atrás de uma interface. Implementa Windows Graphics Capture e DXGI Desktop Duplication. Seleciona automaticamente conforme origem e compatibilidade. Oferece escolha manual nas definições avançadas. Explica combinações indisponíveis e nunca substituas silenciosamente uma janela pelo monitor inteiro.

Prioriza escala e conversão de cor na GPU. Usa Media Foundation para H.264 e HEVC de baixa latência. Negocia resolução e FPS antes de alocar superfícies. Define no contrato os formatos H.264 e HEVC, parâmetros do descodificador, timestamps e envio de quadros-chave. Evita cópias para CPU quando possível. Sob pressão descarta quadros antigos antes da codificação. Se perder referências codificadas, recupera com quadro-chave.

Captura a saída do sistema por WASAPI loopback, codifica com Opus estéreo a 48 kHz e 128 kbps e usa a mesma base temporal do vídeo. Não abras o microfone.

Liga os controlos de sessão e diagnóstico a dados reais. Interrompe captura ao bloquear o PC ou terminar a sessão. Trata mudança de resolução, perda do monitor e codificador indisponível. Testa arranque e paragem repetidos, libertação de recursos e mudança de perfil sem novo emparelhamento.


## Seleção de monitor no Windows 10

Enumera os monitores ligados, identifica o principal e mostra nome, resolução e seleção ativa. Permite ao anfitrião escolher a origem e autorizar as opções disponíveis no Android. No modo monitor captura só o monitor selecionado. Valida cada pedido contra a lista atual. Ao trocar, reconfigura captura, escala e codificação, envia a nova configuração e um quadro-chave e confirma o monitor aplicado. Preserva áudio, comandos e sessão.

Testa monitores com DPI, orientação e resoluções diferentes. Se o ativo desaparecer, suspende o vídeo, limpa a imagem no cliente e pede nova seleção. Nunca exponhas outro monitor automaticamente. Documenta a compilação do Windows 10 testada e verifica também o controlador virtual nessa versão.

## Codificação, janela e áudio

Deteta e testa os codificadores disponíveis em Intel, NVIDIA e AMD. Se a aceleração falhar, ativa codificação por CPU automaticamente e apresenta aviso persistente no servidor com perfil aplicado e impacto possível. Mede primeiro 720p60 no PC de referência.

Permite escolher uma janela específica em vez do monitor inteiro. Valida o isolamento com janelas sobrepostas. Ao fechar ou perder a origem, suspende a imagem sem revelar o ambiente de trabalho. Usa SDR e redimensiona apenas o vídeo. Mantém resolução e frequência físicas. Mostra o cursor automaticamente em uso, com opções sempre visível e oculto.

Transmite todo o áudio do sistema mesmo ao capturar uma janela. Informa o utilizador deste alcance. Por defeito reproduz apenas no Android, com opção de saída simultânea no PC. Valida que silenciar a saída local mantém a captura audível. Restaura a configuração anterior no fim ou após falha, respeitando alterações feitas pelo utilizador durante a sessão.

## Administração e privacidade

Lista dispositivos autorizados com nome, última ligação, seis permissões da etapa 01, política de reconexão e revogação individual. Ao bloquear o Windows suspende imagem, áudio e comandos até desbloqueio local. Não implementes ocultação do monitor físico. Disponibiliza atalho global configurável de emergência para encerrar a sessão e interromper tentativas de retoma. Deteta conflitos de teclas.

Oferece ativação opcional de Não Incomodar durante a transmissão. Verifica suporte no Windows instalado e restaura o estado anterior ao terminar. Informa quando a integração estiver indisponível.

Mantém localmente erros, métricas de desempenho e eventos de ligação. No histórico inclui data, dispositivo, duração, qualidade, latência média, FPS e motivo de desconexão. Exclui credenciais, convites, imagens, áudio e texto introduzido. Sem telemetria externa. Permite apagar dados locais por categoria, incluindo histórico, registos, dispositivos e preferências.

## Execução e distribuição (85–92)

Entrega instalador e versão portátil com instruções offline e requisitos explícitos para ADB e comando virtual. Executa como aplicação da sessão do utilizador. Solicita elevação apenas para operações de instalação ou configuração que a exijam. Ao abrir, inicia o servidor imediatamente em espera. O arranque automático com o Windows fica desativado por defeito. Quando ativado, arranca apenas na bandeja.

Minimizar envia a janela para a barra de tarefas. Na primeira utilização do X, pergunta se deve sair ou recolher à bandeja e memoriza a escolha. Permite revê-la nas definições. Sair encerra a sessão e liberta recursos.

## Janela e sessão (93–100)

- Parte do formato compacto do Figma, com barra de título personalizada e redimensionamento responsivo. Persiste posição, tamanho e monitor. Se o monitor desaparecer, recupera a janela numa área visível. Mantém «Sempre visível» desativado inicialmente.
- Permite configurar se a janela permanece aberta, minimiza imediatamente ou após alguns segundos ao ligar. Na vista principal da sessão apresenta nome do Android, transporte, duração, latência e monitor ou janela transmitida. Reserva resolução, FPS, bitrate e codificador para diagnóstico.
- Oferece pausa/retoma, desconexão, seleção da origem, silêncio de áudio, bloqueio de comandos remotos, qualidade e diagnóstico. A pausa local suspende vídeo, áudio e comandos. O Android substitui o quadro por «Transmissão pausada pelo anfitrião» no idioma escolhido.

## Bandeja e notificações (101–104)

Indica estado por cor, símbolo e texto acessível. Usa cinzento para parado, azul para disponível, verde para ligado, amarelo para instável e vermelho para erro. Mantém a indicação de transmissão na bandeja e na janela. No menu inclui Abrir RemotePlay-RS, Iniciar/Parar servidor, Pausar/Retomar, Desligar dispositivo, Selecionar monitor, Mostrar QR Code, Definições, Diagnóstico e Sair. Sincroniza as ações com a janela e desativa as inaplicáveis. Permite configurar notificações importantes por categoria.

## Energia e carga (105–110)

Em espera conserva apenas a interface, ligação e emparelhamento. Inicia captura e codificação após autorização. Durante a transmissão impede suspensão automática do PC e torna configurável manter o monitor ligado. Liberta os pedidos de energia no fim ou em erro.

Equilibra automaticamente recursos entre jogo e transmissão. Sob sobrecarga adapta a qualidade e mostra aviso discreto com o motivo. Distingue saturação local de degradação da rede. Mostra CPU, RAM, GPU, utilização do codificador e tráfego de rede no diagnóstico. Se um contador não estiver disponível, identifica-o em vez de apresentar zero.

## Diagnóstico local (152–163)

Executa verificação rápida inicial de captura, codificadores, áudio, recursos, ADB e gamepad virtual. Oferece teste completo com o Android para captura, codificação, rede, áudio, descodificação e comandos. Mostra resultado por componente, motivo e solução provável. Desativa só a funcionalidade afetada. Inclui teste interativo de latência que assinala visualmente no Windows cada toque de teste recebido, sem enviar o comando ao jogo.

Aplica as seguintes regras a ambos os clientes de diagnóstico, Windows e Android. Apresenta gráficos apenas no painel fora da transmissão. Mantém depuração avançada desativada inicialmente. Guarda histórico de diagnóstico local por 30 dias, incluindo limpeza de registos expirados. Exporta TXT e JSON com versões, hardware, codecs, capacidades, estatísticas, erros recentes e configurações. Filtra dados sensíveis e identificadores pessoais antes de gravar, mesmo em depuração. Nenhum envio externo automático.

## Arquitetura Windows x64 (200–203, 210–216)

Separa a interface Slint do motor em módulos no mesmo processo. Uma falha fatal da interface encerra toda a aplicação. Cancela a sessão, neutraliza entradas e liberta recursos quando possível. Testa a recuperação de estado após encerramento abrupto. Implementa CLI completa com ajuda, estado, gestão do servidor e sessão, dispositivos, permissões, origem, áudio, perfis e diagnóstico. Usa as mesmas regras de autorização da interface e documenta códigos de saída.

Seleciona o codificador automaticamente e permite escolha manual nas definições avançadas. Oferece intervalo de quadros-chave, controlo de bitrate, perfil H.264, baixa latência e qualidade com predefinições compatíveis. Valida suporte antes de aplicar. Testa também a alternativa por software via Media Foundation e documenta limitações.

## Contrato de execução

**Objetivo** — Entregar captura, transmissão e controlo do servidor Windows.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M2.3](tasks/M2.3.md), [M3.1](tasks/M3.1.md), [M3.2](tasks/M3.2.md), [M4.1](tasks/M4.1.md), [M9.1](tasks/M9.1.md), [M9.2](tasks/M9.2.md), [M10.2](tasks/M10.2.md).

**Ficheiros a criar ou modificar** — crates/{pairing,core}/, apps/, crates/{capture,video,platform-windows}/, apps/android/, apps/windows/, crates/platform-windows/, crates/audio/, crates/{core,video}/, crates/capture/, crates/diagnostics/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
