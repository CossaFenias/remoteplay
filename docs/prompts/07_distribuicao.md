# 07 · Distribuição e atualizações (207, 225, 228–245)

Atua como engenheiro de distribuição. Lê o guia mestre e os resultados da etapa 06. Usa RemotePlay-RS Server (remoteplay.exe), RemotePlay-RS Client (com.cossa.remoteplay), autor Cossa e versão inicial 0.1.0-dev com SemVer. Mantém o projeto pessoal no repositório público CossaFenias/remoteplay, sem atribuir licença aberta. Bloqueia Beta e Stable perante avisos de compilação. Implementa o empacotamento em GitHub Actions. Mantém a instalação completa e as atualizações manuais utilizáveis sem internet. Aplica o [guia de compilação remota](../COMPILACAO.md). O push de ramo só executa verificações leves. A execução manual gera pacotes de teste sem release. O push de uma tag de versão válida desencadeia compilação e release automática após validação. O agente precisa de autorização explícita para commit e push, incluindo tags.

Publica individualmente o ZIP portátil com remoteplay.exe, o instalador offline, a variante leve e os APKs ARMv7 e ARM64. Confirma que cada download é independente. Não descarregues automaticamente os pacotes para o PC.

## Windows x64

1. Gera um instalador completo offline .exe com assistente gráfico, uma alternativa leve com configuração assistida e um ZIP portátil. Verifica versão e arquitetura Windows, componentes multimédia e espaço livre. Documenta a obtenção prévia dos componentes que não possam ser redistribuídos. Distingue limitações opcionais de impedimentos à instalação.
2. Permite escolher pasta, atalhos no ambiente de trabalho e menu Iniciar, arranque com Windows inicialmente desativado e preparação do ADB. Exige consentimento específico para instalar o controlador virtual ou configurar acesso à rede local. Preserva o funcionamento das restantes opções em caso de recusa.
3. Ao desinstalar, pergunta se o utilizador quer conservar configurações, histórico e dispositivos autorizados. Pergunta antes de remover o controlador virtual e preserva componentes partilhados. Valida o comportamento portátil definido na etapa 01.

## Android

Distribui APK direto por arquitetura, um ARMv7 e um ARM64, identificando claramente as versões. Não gera APK universal para distribuição. Documenta instalação manual e atualização offline. Reserva publicação em loja, transferência por QR local e instalação assistida via USB para fases posteriores.

## Canais e artefactos

Mantém Development, Beta e Stable. Separa identificadores e configurações de desenvolvimento e produção para coexistirem. Mostra em Sobre nas duas aplicações a versão, protocolo, licenças e dados de compilação. Mantém CHANGELOG.md. Não inclui verificações online de atualização. Explica incompatibilidades e atualização manual.

No GitHub Actions executa verificações da etapa 06 aplicáveis aos runners, compila e valida os pacotes. Distingue testes em hardware pendentes. Gera nomes com versão, canal e arquitetura, ficheiro de somas de verificação e changelog. Não incluas chaves de assinatura nos artefactos. Assinala pacotes sem assinatura de lançamento.

## Aceite

Testa instalação limpa offline, atualização com migração e preservação das preferências, coexistência Development/Stable, recusa dos componentes opcionais e desinstalação seletiva. Verifica em cada APK as bibliotecas da ABI correta. Entrega matriz de artefactos, versões, comandos de reprodução, resultados e limitações.

## Contrato de execução

**Objetivo** — Preparar pacotes reproduzíveis.

**Contexto** — consulta o [registo de requisitos](../REQUIREMENTS.md) e aplica apenas a parcela do componente pedida na tarefa.

**Dependências** — segue o [roteiro](../ROADMAP.md). Tarefas associadas — [M12.2](tasks/M12.2.md).

**Ficheiros a criar ou modificar** — packaging/, .github/workflows/, CHANGELOG.md.

**Restrições técnicas** — Segue o [guia de compilação remota](../COMPILACAO.md). Compila apenas em runners alojados pelo GitHub Actions. Para testes locais usa pacotes pré-compilados. respeita [AGENTS.md](../../AGENTS.md), o [contrato técnico](../architecture/README.md) e as decisões acima.

**Critérios de aceitação** — verifica o resultado observável definido no roteiro e regista desvios por requisito.

**Testes obrigatórios** — executa o AT da tarefa, verificações de regressão afetadas e [plano de qualidade](../testing/README.md) aplicável.

**Evidências de execução** — associa os IDs aos ficheiros e resultados no [relatório de versão](../testing/REPORT.md).

**Formato da resposta final** — resume ficheiros, requisitos, comandos, resultados, revisão, limitações e progresso.
