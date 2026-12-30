# 00 · Reproduzir o protótipo navegável

Atua como engenheiro de interfaces. Lê o README desta pasta e abre o [Figma](https://www.figma.com/proto/yBGD617Nv4kcDBGaOYYEkw/RemptePlay-Prototype?node-id=2-13&p=f&scaling=min-zoom&content-scaling=fixed&page-id=0%3A1&starting-point-node-id=2%3A13&show-proto-sidebar=1). Percorre os dois fluxos a partir de Android · Connect e Windows · Start server. Usa a [auditoria M0.0](../design/AUDIT.md) e os [tokens partilhados](../design/tokens.json). Atualiza docs/design/NAVIGATION.md com uma linha por estado, identificador do frame, ação, destino, retorno e captura de referência disponível. Distingue observação, estimativa e decisão de produto. Se faltar acesso, usa as referências abaixo e marca as lacunas.

## Referências observadas

- Android em paisagem, área visível de cerca de 840 × 400 no navegador. Cabeçalho RemotePlay-RS / ANDROID CLIENT, selo PROTOTYPE DEMO, etapa 01 / PAIR A HOST, título Connect to your PC. Alinha três cartões, com Wi-Fi em destaque azul à esquerda, USB / ADB ao centro e Preferences mais estreito à direita. Preserva Open QR scanner, Enter PIN, Saved hosts e Stream quality. Rodapé com estado local, PT-BR, High contrast e Tablet preview.
- Em Choose stream quality, mantém o painel explicativo à esquerda e a seleção à direita. Performance 720p60, Balanced 1080p60 recomendado e selecionado na referência, Quality 1440p60. Realça a linha ativa e o botão. Verifica Back e o resumo na página inicial.
- Windows compacto, cerca de 360 × 520 na referência. Cabeçalho RemotePlay-RS / WINDOWS SERVER, indicador verde Server ready · local only, Waiting for connection, cartão horizontal com QR à esquerda e IP e portas à direita. PIN USB agrupado em dois trios com contagem de 2 minutos. Grelha de dois botões por linha para Session controls, Diagnostics e prévias Wi-Fi e USB. Rodapé com idioma e contraste.
- Fundo azul muito escuro, painéis ligeiramente mais claros, contornos finos, ícones lineares, títulos brancos, texto secundário cinza e ações azuis. Mede fontes, cores, margens e raios no original quando possível. Exclui a moldura do navegador e a barra do Figma.

## Novos requisitos de interface

Inclui na demo um seletor de monitor com dois monitores simulados e um editor de comandos com prévia Xbox e PlayStation. Demonstra deslocação, tamanho, transparência e alternância entre analógicos fixos por defeito e flutuantes. Segue as regras de toque da etapa 05. Conserva os ecrãs iniciais e usa o estilo do Figma nas vistas adicionais. Identifica no mapa os elementos acrescentados por requisito do utilizador. Testa o editor em telemóvel e tablet.

## Implementação e aceite

Respeita as [diferenças de produção](../design/VISUAL_ACCEPTANCE.md). Mantém a validação das camadas pendente onde só existirem JPEGs. Usa o logótipo original, a paleta exata do Figma e o catálogo de componentes. Valida cada vista por comparação manual e automática, com desvio geométrico máximo de 2 px lógicos. Constrói as interfaces com dados locais determinísticos e um adaptador de sessão substituível. Mantém as prévias e selos de simulação numa variante demo isolada. Agrupa estilos e textos reutilizáveis. Conserva o inglês inicial e testa PT-PT, PT-BR, alto contraste e tablet. Respeita áreas seguras e escala de texto.

Compara capturas lado a lado à mesma escala, sobrepõe a referência e corrige diferenças de alinhamento, quebras de linha, seleção e contraste. Regista divergências por frame. Verifica cada rota e retorno com testes de interface. Não declares fidelidade de ecrãs que não conseguiste inspecionar.

## Diferenças entre demonstração e produto

Mantém os três cartões originais na demo. Na versão real acrescenta 30 FPS às opções de 720p e 1080p sem alterar a hierarquia visual. Representa janela e monitor, bitrate automático/manual, saída de áudio e aviso de codificação por CPU no Windows. Prototipa também os estados do editor da etapa 05.

## Estados de ligação e acesso

Simula os cartões dos PCs com nome, IP, estado e latência, o leitor QR e a resposta de servidor ocupado. Mostra o pedido de confirmação Wi-Fi no Windows e a confiança opcional. Inclui o teste de rede, a proposta de mudança para USB, a reconexão com imagem desfocada, contagem decrescente e Cancelar. Demonstra a alternância Desktop/Gamepad, permissões indisponíveis, histórico e limpeza por categoria. Mantém as vistas adicionais identificadas no mapa.

## Fidelidade e apresentação (93–98, 111–122)

Usa o Figma como referência para composição, tipografia, ícones, espaçamento e interações. Adapta o tamanho às dimensões e à densidade do dispositivo. Prioriza ícones originais disponíveis e documenta substituições visualmente próximas. Implementa transições rápidas e discretas. Usa inglês e tema escuro na primeira abertura, com tema claro opcional e traduções distintas para PT-PT e PT-BR.

No Windows mantém a barra de título personalizada e as proporções compactas iniciais. Verifica o redimensionamento e a navegação por teclado. No Android reproduz o layout específico de tablet e a abertura das definições de sessão observados no protótipo. Documenta qualquer comportamento que ainda falte observar.

Reserva dados fictícios, PROTOTYPE DEMO, SIMULATED, Preview Wi-Fi, Preview USB e Tablet preview exclusivamente para os testes visuais internos. Exclui estes elementos e rotas das versões distribuídas. Mantém o suporte real a tablets.

## HUD e avisos (141–150)

Reproduz apenas o HUD compacto com FPS de captura, FPS recebidos e ping RTT p95. Inicia visível no canto superior esquerdo. Permite movê-lo, ajustar tamanho e cor do texto, transparência, fundo e opacidade do fundo. A qualidade é indicada apenas por cores (verde, azul, amarelo e vermelho). Mantém os valores legíveis com os dois temas. Simula o aviso discreto de ligação instável com HUD oculto. Coloca os gráficos apenas no diagnóstico fora da transmissão.

## Contrato de execução

**Objetivo** — Reproduzir e validar os fluxos do Figma.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M0.0](tasks/M0.0.md), [M1.1](tasks/M1.1.md), [M1.2](tasks/M1.2.md), [M10.1](tasks/M10.1.md).

**Ficheiros a criar ou modificar** — assets/, docs/design/, apps/windows/, apps/android/, assets/translations/, crates/diagnostics/.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
