# Compilação remota e releases

Decisões Q301–306 para [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Endereço Git fornecido pelo proprietário — `https://github.com/CossaFenias/remoteplay.git`.

O repositório é público por decisão do proprietário. Trata os ficheiros, registos e artefactos do Actions como públicos. Usa o endereço noreply do GitHub nos commits deste projeto. Exclui credenciais, dados pessoais e chaves de assinatura. O envio de tags de versão implica publicação pública quando M12.2 estiver implementada.

## Verificar M1.1 no Windows x64

1. No [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml) mantém `cold` ativo para uma validação completa. Ativa `windows_only` se precisares de repetir apenas o teste visual e as verificações do workspace Windows. Deixa `windows_lock` e `refresh_locks` desativados. Esses modos destinam-se à revisão das dependências.
2. Confirma o SHA da execução e o resultado dos testes. Escolhe apenas o artefacto que pretendes testar. Compara o SHA-256 do ZIP com o valor do Actions antes de extrair. Os ficheiros são temporários. Se expirarem, repete a execução manual no ramo pretendido.
3. Para explorar a interface extrai `windows-visual-demo` com a licença da fonte e abre `remoteplay.exe`. O executável padrão do teste de identidade continua sem interface. O protótipo simula a sessão, o QR e a área de notificação. Não transmite dados nem guarda permissões.
4. Clica no símbolo do monitor ou usa F1 para abrir as preferências. F2 alterna o tema, F3 muda o idioma, F4 altera o contraste e F5 simula a expiração. Na espera usa F6 para testar um pedido Wi-Fi. Esc regressa e F10 fecha a demonstração. Consulta a [navegação](design/NAVIGATION.md).
5. Para comparar os quadros extrai `windows-visual-review` e abre `index.html` offline. O relatório inclui diferenças e medições em `geometry.csv`. O pacote opcional `windows-brand-proposals` contém os ícones provisórios. O [AT-M1.1](testing/M1.1.md) identifica as limitações e conserva as comparações.

## Verificar M0.2

1. No [build manual](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml), seleciona o ramo, mantém a execução sem cache e deixa **Resolve Android dependency locks only for review** desmarcado. Essa segunda opção destina-se apenas à revisão de dependências e não produz APKs.
2. Confirma o SHA, os resultados Rust e JVM, o lint, a assinatura e o conteúdo de cada APK. O [script do runner](../scripts/build_android.sh) usa os dois alvos Rust Android e verifica bibliotecas, símbolos JNI e API mínima. O teste JVM usa uma biblioteca Linux que fica fora dos APKs.
3. Para testar fisicamente, identifica o Android autorizado com `adb shell getprop ro.product.cpu.abilist` e `adb shell getprop ro.build.version.sdk`. Escolhe apenas `android-armeabi-v7a` ou `android-arm64-v8a`, mais `android-instrumentation` da mesma execução. Confere tamanhos antes de descarregar e compara o SHA-256 dos arquivos com os metadados do Actions. Extrai os APKs. O APK de instrumentação é exclusivo dos testes.
4. Liga um único aparelho de teste por USB. O [teste no dispositivo](../scripts/test_bridge.ps1) confirma a ABI e recusa substituir instalações de desenvolvimento. Executa o comando abaixo com os caminhos dos APKs verificados. Para ARM64 usa `arm64-v8a` e o ficheiro respetivo.

```powershell
./scripts/test_bridge.ps1 -Abi armeabi-v7a -AppApk ./remoteplay-armeabi-v7a-debug.apk -TestApk ./remoteplay-instrumentation.apk
```

Espera `PASS 1000 cycles`, código `-1`, a API do aparelho e 32 ou 64 bits conforme a biblioteca. A aplicação ainda não tem atividade de arranque. Repete em cada ABI na API 21. Regista dispositivo, versão, ABI, SHA e resultado, sem número de série. Os dois pacotes de desenvolvimento permanecem instalados após o ensaio. Só remove instalações ou dados com autorização.

## Histórico de M0.1

1. Após o push autorizado, abre [Branch checks](https://github.com/CossaFenias/remoteplay/actions/workflows/checks.yml). Confirma o SHA e apenas o trabalho `metadata`, sem compilação nem artefactos.
2. Em [Build on GitHub](https://github.com/CossaFenias/remoteplay/actions/workflows/build.yml), escolhe **Run workflow**, ramo `main`, e mantém **Skip dependency cache** marcado. Confirma o mesmo SHA e o evento manual. Os dois trabalhos usam diretórios de dependências isolados. O cache opcional de Gradle só é restaurado quando desmarcas a opção. Não há cache de resultados de compilação.
3. Verifica a execução do programa Windows, o APK assinado para depuração, os ficheiros de bloqueio e os resumos de tamanho e SHA-256. Os artefactos `windows-x64-probe` e `android-debug-probe` ficam separados no GitHub durante três dias. Não é preciso descarregá-los para verificar a execução.
4. Confirma a ausência de publicação, regista os dois URLs e o SHA no [relatório](testing/0.1.0-dev.md). O executável imprime a versão e termina. O APK não tem atividade de arranque nem código nativo. Os APKs por ABI começam em M0.2.

O fluxo de tags e os pacotes finais abaixo estão previstos para M12.2. Em M0.1 os workflows não publicam releases.

## Limites do ambiente local

- Edita ficheiros, verifica a documentação e inspeciona alterações no PC. Compila exclusivamente em runners alojados pelo GitHub Actions, inclusive em desenvolvimento, depuração, testes e distribuição. Exclui runners próprios e execução local de workflows.
- Mantém Rust, compiladores, Cargo, Gradle, SDK/NDK, dependências nativas e caches de compilação nos runners. Evita sincronização automática de dependências pelo IDE. Não uses compilação local como alternativa em caso de falha, falta de minutos ou ausência de autorização para envio.
- Executa os testes físicos com binários pré-compilados. Se um teste instrumentado exigir APK de teste, gera-o no Actions e disponibiliza-o separadamente para a equipa. Identifica o commit e a execução usados.
- Sem downloads automáticos no PC. Seleciona só o ficheiro necessário. Antes de qualquer download local superior a 100 MB, informa tamanho, finalidade e origem e obtém autorização explícita. Se o tamanho for desconhecido, consulta primeiro os metadados. Se não conseguires excluir a hipótese de ultrapassar o limite, pede autorização antes da transferência. Não dividas transferências para contornar o limite.
- Requer autorização explícita para cada commit e push do agente, incluindo envio de tags. A autorização de commit não abrange push, salvo indicação expressa. A inclusão do URL nos documentos não autoriza o envio. Antes de propor uma tag, avisa que o envio inicia a publicação automática.

## Eventos e efeitos esperados

| Evento | Trabalho no GitHub Actions | Resultado |
|---|---|---|
| Push para ramo | Verificações leves de formatação, metadados, documentação e consistência dos workflows, sem compilação completa | Estado das verificações |
| Execução manual por workflow_dispatch | Compilação, testes e empacotamento dos alvos disponíveis no marco | Artefactos de teste separados, sem publicar release |
| Push de tag de versão v seguida de SemVer válido | Validação da versão, compilação e testes completos, verificação dos pacotes e critérios do canal | Release automática no repositório público após aprovação de todos os critérios |
| Outras tags | Ignorar para efeitos de publicação | Sem release |

A convenção proposta usa, por exemplo, `v0.1.0-beta.1` e `v0.1.0`. Valida a tag completa e a correspondência com a versão do projeto. Marca versões preliminares como pré-lançamentos. Se faltar um pacote, falhar um teste obrigatório ou existir validação física obrigatória pendente, não publiques. Não recries nem sobrescrevas uma versão publicada. Uma execução manual sobre uma tag continua a ser apenas de teste.

## Preparação dos workflows

1. Em M0.1 prepara os fluxos de verificação leve e compilação manual. Usa Windows alojado pelo GitHub para o servidor x64 e Linux alojado pelo GitHub para os APKs. Bloqueia versões e separa caches por plataforma, ABI, ferramentas e ficheiros de bloqueio. Verifica a compilação inicial sem cache.
2. Mantém caches e artefactos no GitHub. Cancela verificações de ramo desatualizadas sem interromper publicações. Evita duplicar builds em pushes de tags. Limita retenção de artefactos temporários e acompanha a utilização da conta.
3. Em M12.2 reutiliza a compilação manual no fluxo de tags. Reserva a permissão de publicação ao trabalho final de release. Publica os mesmos binários validados, com versão, canal, arquitetura, tamanho, somas de verificação e notas do CHANGELOG. Instalação e atualizações no equipamento continuam manuais e offline.

## Ficheiros selecionáveis

| Ficheiro proposto | Utilização |
|---|---|
| RemotePlay-RS-Portable-x64.zip | Executável portátil remoteplay.exe e ficheiros necessários |
| RemotePlay-RS-Setup-x64.exe | Instalador Windows completo offline |
| RemotePlay-RS-Setup-Light-x64.exe | Variante leve com configuração assistida |
| RemotePlay-RS-armeabi-v7a.apk | Android ARMv7 |
| RemotePlay-RS-arm64-v8a.apk | Android ARM64 |

Acrescenta versão e canal aos nomes finais. Disponibiliza cada pacote individualmente tanto nos artefactos de teste aplicáveis como na release. Confirma a ABI exposta pelo Android antes de escolher um único APK. Não é necessário descarregar os instaladores, os dois APKs ou os caches para testar o portátil.
