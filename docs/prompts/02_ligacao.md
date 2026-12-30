# 02 · Emparelhamento local

Atua como engenheiro de conectividade. Lê README e docs/protocol/README.md. Implementa os transportes no âmbito confirmado. Começa com uma mensagem de teste de ida e volta entre dispositivos reais.

- Wi-Fi. Gera QR temporário no Windows com endereço local selecionado, porta, identidade verificável do servidor e convite de uso único. Pede acesso à câmara apenas ao abrir o leitor. Trata recusa, QR expirado e rede indisponível. Mostra IP e portas reais. Os valores 47984 TCP e 47998 UDP são referências visuais.
- USB. Para ADB autorizado pelo utilizador, avalia um túnel TCP com adb reverse e multiplexação de controlo e mídia com prioridade para controlo. Trata cabo removido, autorização pendente e seleção do dispositivo. Remove apenas o mapeamento criado pela aplicação. Usa PIN temporário de seis algarismos, expiração em 120 segundos, limite de tentativas e sem confirmação adicional da aplicação Windows. Mantém a autorização do ADB pelo Android.
- Usa bibliotecas estabelecidas para canais autenticados e cifrados. Vincula mídia e controlo à mesma sessão. Só inicia captura após autorização. Guarda a identidade dos hosts escolhidos no armazenamento protegido da plataforma. Permite esquecer e revogar. Exclui QR, PIN e conteúdo multimédia dos registos.

Aceite — testa convite reutilizado, PIN expirado, revogação, cancelamento, reconexão e perda do cabo ou Wi-Fi. Confirma que nenhum fluxo exige internet no modo local.

Valida o leitor QR, o canal cifrado, o armazenamento protegido e o túnel USB em Android 5.0 ARMv7. Testa a câmara tanto no modelo de permissões da API 21 como nas versões que pedem autorização em execução. Evita dependência obrigatória de serviços online.

## Descoberta e primeiro acesso

- Descobre servidores locais ao abrir e por botão. Permite desligar a procura automática. Apresenta cartões com nome, IP, estado e latência. Para PCs novos, abre o leitor QR. Não ofereças ligação manual por IP. Renova o convite de uso único a cada 120 segundos e exige confirmação no Windows no primeiro emparelhamento Wi-Fi.
- Deteta ADB instalado e oferece configuração assistida offline a partir de ficheiros locais. Deteta e apresenta automaticamente o Android ligado por cabo. Aguarda ação do utilizador para iniciar.
- Suporta rede local convencional e hotspots criados por qualquer dos dois dispositivos. Executa diagnóstico automático antes de transmitir e disponibiliza repetição manual com latência, perda e débito útil. Mede entre os dois dispositivos sem serviços externos.
- Oferece «Confiar neste dispositivo». Só persiste a confiança por opção explícita, até revogação manual. Para cada dispositivo, permite reconectar automaticamente ou exigir confirmação no Windows.

## Continuidade

Ao ligar o cabo durante Wi-Fi, pergunta antes de mudar. Ao remover o cabo, tenta por defeito passar para Wi-Fi previamente autorizado. Permite desativar essa passagem. Respeita sempre a política de confirmação do dispositivo. Sem autorização Wi-Fi, mantém o fluxo de emparelhamento por QR. Aplica o prazo global de 30 segundos da etapa 01 sem reiniciar o contador a cada tentativa.

## Calibração (155–158)

Na primeira ligação autorizada avalia PC, Android e rede e recomenda um perfil com base em medições. Disponibiliza repetição manual e distingue recomendação de alteração automática por incapacidade. Identifica a causa provável de problemas com evidências e sugere ações concretas. Se não for possível isolar a causa, informa a incerteza.

## Transporte (217–222)

Em Wi-Fi usa TCP para controlo e UDP para vídeo e áudio. Autentica os canais e cifra o conteúdo. Mantém um canal lógico separado e prioritário para comandos, inclusive no túnel TCP USB/ADB. Testa comandos durante saturação de vídeo. No USB documenta os limites da multiplexação TCP. Começa a recuperação de perdas com pedido de quadro-chave. Avalia FEC e retransmissão seletiva só após medir perdas e atraso.

## Contrato de execução

**Objetivo** — Ligar dispositivos autorizados pela rede local e por USB.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M2.1](tasks/M2.1.md), [M2.2](tasks/M2.2.md), [M2.3](tasks/M2.3.md), [M5.1](tasks/M5.1.md), [M10.2](tasks/M10.2.md).

**Ficheiros a criar ou modificar** — crates/{protocol,transport,core}/, docs/protocol/, crates/pairing/, apps/, crates/{pairing,core}/, crates/{transport,pairing}/, crates/diagnostics/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
