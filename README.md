# Aurora OBD2 — Fiat Freemont Edition

Aplicativo Android experimental para diagnóstico OBD-II genérico da Fiat Freemont.

## Primeira versão (0.0.1)

- Pareamento/conexão com adaptadores Bluetooth Classic ELM327 (SPP).
- Inicialização AT básica e seleção automática de protocolo.
- Leitura de DTC armazenados via Service 03.
- Leitura de RPM (010C), temperatura do líquido de arrefecimento (0105), velocidade (010D) e tensão reportada pelo adaptador (ATRV).
- Comando de limpeza Service 04 com confirmação explícita.

## Limitações importantes

Esta versão é somente um primeiro leitor OBD-II genérico para o módulo de motor/emissões. Ela **não** faz varredura completa de módulos Fiat/Chrysler e não promete acesso a ABS, airbag, BCM, câmbio/TCM ou outros módulos.

A Freemont (plataforma JF) utiliza redes CAN-C e CAN-IHS. O acesso a módulos adicionais pode exigir interface compatível, gateway/adaptador CAN adequado e implementação de serviços/protocolos específicos. Não envie comandos de configuração, codificação ou atuadores sem documentação e validação.

A qualidade dos adaptadores ELM327 varia bastante. Muitos clones identificados como V1.5/V2.1 não implementam corretamente todos os comandos. O aplicativo foi desenhado para Bluetooth Classic SPP; adaptadores Wi-Fi ou BLE não são suportados nesta versão.

## Como usar

1. Ligue a ignição (motor desligado para a primeira conexão).
2. Pareie o adaptador OBD2 nas configurações Bluetooth do Android. PIN comum pode ser 1234 ou 0000, conforme o fabricante.
3. Abra Aurora OBD2 e selecione o adaptador pareado.
4. Conecte e leia os códigos ou parâmetros.

Use somente com o veículo parado. Registre os DTC antes de limpar. Apagar códigos não corrige a causa e pode apagar dados úteis de diagnóstico.

## APK

Cada push na branch `main` inicia o GitHub Actions. O APK de depuração fica disponível em **Actions → Build Android APK → Artifacts**. É um APK debug assinado automaticamente para instalação manual; não é uma versão Play Store.

## Atualização pelo próprio aplicativo

O aplicativo consulta automaticamente a API de Releases deste repositório ao iniciar e também oferece o botão **Verificar atualizações**. Quando encontra uma versão mais recente, baixa o arquivo `app-release.apk` anexado à Release e abre o instalador do Android. Por segurança, o Android exige confirmação do usuário; o app não consegue instalar silenciosamente sem privilégios especiais.

As atualizações precisam ser assinadas sempre com o mesmo keystore. Antes de publicar a primeira Release, configure estes GitHub Actions repository secrets:

- `AURORA_KEYSTORE_BASE64`: arquivo JKS codificado em Base64.
- `AURORA_KEYSTORE_PASSWORD`: senha do keystore.
- `AURORA_KEY_ALIAS`: alias da chave.
- `AURORA_KEY_PASSWORD`: senha da chave.

Guarde uma cópia segura do keystore e das senhas. Se perder a chave ou trocar por outra, o Android recusará a atualização por cima da instalação existente.

Para publicar uma nova versão, incremente `versionCode` (sempre crescente) e altere `versionName` em `app/build.gradle.kts`; depois crie e envie uma tag como `v0.0.2`. O workflow **Publish signed Android release** compila e publica o APK na página Releases. O app procura a última Release estável e instala o APK anexado.

Cada push em `main` continua gerando um APK debug em **Actions → Build Android APK → Artifacts**. Esse APK é para testes; use as Releases assinadas para atualizações instaláveis sobre uma versão já instalada.

## Próximas etapas

- Melhorar parser de respostas multi-frame e códigos DTC.
- Adicionar freeze-frame e readiness monitors.
- Adicionar gráficos e histórico.
- Investigar CAN-IHS e módulos específicos da Freemont com hardware compatível.
