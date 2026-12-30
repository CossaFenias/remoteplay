# Instruções permanentes para o RemotePlay-RS

## Antes de alterar o projeto

1. Lê README.md, PROGRESS.md, docs/ROADMAP.md e docs/prompts/README.md. Identifica a tarefa solicitada, o respetivo prompt em docs/prompts/tasks e as linhas correspondentes em docs/REQUIREMENTS.md. Consulta os prompts de componente indicados. A numeração dos componentes não define a sequência do roteiro.
2. Inspeciona os ficheiros existentes e preserva alterações locais. Respeita a instrução mais recente do utilizador. Se houver ambiguidade relevante para produto, compatibilidade ou âmbito, pede esclarecimento. Resolve escolhas técnicas reversíveis e documenta o motivo em docs/decisions.
3. Distingue tarefas documentais de implementação. A aprovação do plano não inicia M0. Trabalha no âmbito pedido e executa as tarefas dependentes apenas quando abrangidas pelo pedido.

## Compilação e tráfego local

- Segue [docs/COMPILACAO.md](docs/COMPILACAO.md) em todas as tarefas. Compila exclusivamente em runners alojados pelo GitHub Actions no repositório CossaFenias/remoteplay. Nunca compiles no PC nem instales nele a cadeia de compilação. Encaminha testes que compilam código para o Actions.
- Faz verificações documentais e testes físicos locais com pacotes já compilados. Evita downloads automáticos. Exige autorização explícita antes de qualquer download local superior a 100 MB.
- Sem execução remota disponível, regista a validação como pendente. Usa o URL da execução e o SHA como evidência.

## Desenvolvimento

- Escreve identificadores, comentários e documentação técnica em inglês. Usa português nos prompts, guias e acompanhamento. Mantém os textos da aplicação em recursos traduzíveis.
- Usa Rust Stable fixado, Cargo Workspace, Slint e Kotlin/Compose com API 21. Preserva x64 Windows e as duas ABIs Android aprovadas. Confirma dependências e licenças antes de as adotar. Versiona lockfiles.
- Limita unsafe a integrações nativas indispensáveis. Documenta invariantes, propriedade dos buffers, tempos de vida, sincronização e caminhos de libertação. Mantém operações pesadas fora das threads da interface e limita as filas.
- Conserva o funcionamento offline e as permissões por dispositivo. Exclui credenciais e conteúdo pessoal de logs, testes e relatórios. Não inclui material de demonstração nos pacotes finais.
- Antes de alterar interfaces consulta [M0.0](docs/prompts/tasks/M0.0.md), docs/design/NAVIGATION.md, tokens.json em docs/design e VISUAL_ACCEPTANCE.md na mesma pasta. Reutiliza os tokens em Slint e Compose. Não redesenhes componentes representados nem substituas a referência por valores predefinidos da plataforma. Exige evidência manual e automática por quadro com tolerância de 2 px lógicos. Usa o Figma e o catálogo de componentes. Regista alterações deliberadas à referência e os estados ainda sem evidência. Testa as três traduções e os dois temas.

## Verificação e entrega

1. Executa o teste AT da tarefa e as verificações aplicáveis em docs/testing/README.md. Investiga falhas, corrige e volta a testar. Se faltar equipamento, indica o cenário pendente, o dispositivo necessário e a razão. Identifica simulações.
2. Revê desempenho, memória, concorrência e manutenção. Confere cancelamento, erros, compatibilidade e regressões. Para alterações documentais verifica ligações, identificadores e coerência.
3. Atualiza PROGRESS.md em cada tarefa. No relatório da versão associa cada REQ ao caminho real de implementação, teste, resultado e evidência. Mantém CHANGELOG.md e as decisões relevantes. Não marques como concluído trabalho sem a verificação exigida.
4. Responde com alterações, ficheiros, testes e resultados, limitações, decisões técnicas e próximo marco. Não inventes medições.
5. Aguarda autorização explícita para commit e para push, incluindo tags. Um push de ramo só executa verificações leves. A compilação completa é manual ou por tag de versão. O envio autorizado de uma tag válida desencadeia a release automática após validação no repositório público. Antes de enviar, revê ficheiros, metadados de autoria, logs e artefactos para evitar expor dados pessoais.
