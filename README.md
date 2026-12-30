# RemotePlay-RS

[![Made with Slint](https://raw.githubusercontent.com/slint-ui/slint/master/logo/MadeWithSlint-logo-whitebg.png)](https://slint.dev)

Projeto de Cossa para uso pessoal, com repositório público. O RemotePlay-RS Server transmite um monitor ou janela do Windows para o RemotePlay-RS Client em Android, por Wi-Fi local ou USB. O cliente permite jogar com comandos táteis e utilizar rato e teclado no modo Desktop.

**Estado atual** — M0.2 da versão `0.1.0-dev` com [build aprovado](https://github.com/CossaFenias/remoteplay/actions/runs/52784223719) e 2 000 ciclos no Galaxy A03 Core (ARMv7, Android 11). Falta validar em Android 5.0 nas duas ABIs. A [ponte Android](docs/decisions/M0.2.md) liga Kotlin ao núcleo Rust e permite testar a criação e a libertação de buffers. Os APKs de desenvolvimento são separados por ABI e o teste físico usa instrumentação. Ainda não há interface, sessão ou transmissão. O repositório indicado é [CossaFenias/remoteplay](https://github.com/CossaFenias/remoteplay). Não foi escolhida uma licença de código aberto.

## Compilação exclusiva no GitHub Actions

Consulta o [guia de compilação e releases](docs/COMPILACAO.md). Cada push de ramo executa apenas [verificações leves](.github/workflows/checks.yml). O [build manual](.github/workflows/build.yml) prepara artefactos de teste. A publicação automática por tag está prevista para M12.2. Escolhe só o pacote necessário para cada dispositivo. Downloads locais superiores a 100 MB exigem autorização prévia.

## Auditoria visual M0.0

Abre a [galeria local](docs/design/gallery.html) para consultar 46 referências de Windows, Android e tablet. O [relatório](docs/design/AUDIT.md) distingue medições, estimativas e alterações intencionais. Consulta a [etapa M0.0](docs/prompts/tasks/M0.0.md) antes de rever o desenho.

## Por onde começar

1. Lê as [instruções dos agentes](AGENTS.md) e o [guia mestre](docs/prompts/README.md).
2. Consulta o [roteiro](docs/ROADMAP.md) e o [progresso](PROGRESS.md).
3. Consulta o [relatório da versão](docs/testing/0.1.0-dev.md) para distinguir a validação remota dos testes físicos. O primeiro resultado visual será M1.

## Referências

- [Requisitos e rastreabilidade](docs/REQUIREMENTS.md)
- [Arquitetura](docs/architecture/README.md) e [protocolo](docs/protocol/README.md)
- [Catálogo visual](docs/design/README.md) e [decisões](docs/decisions/README.md)
- [Plano de qualidade](docs/testing/README.md) e [modelo de relatório](docs/testing/REPORT.md)
- [Distribuição](docs/prompts/07_distribuicao.md) e [histórico de alterações](CHANGELOG.md)

### Identidade

| Plataforma | Produto | Identificador |
|---|---|---|
| Windows 10+ x64 | RemotePlay-RS Server | `remoteplay.exe` |
| Android 5.0+ | RemotePlay-RS Client | `com.cossa.remoteplay` |

Usa SemVer e canais Development, Beta e Stable. Os dois APKs destinam-se a ARMv7 e ARM64. A instalação e a utilização devem funcionar offline.
