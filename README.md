# Aurora OBD2 — Fiat Freemont Edition

Aplicativo Android experimental para diagnóstico OBD-II genérico da Fiat Freemont.

## Primeira versão (0.1.0)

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

## Próximas etapas

- Melhorar parser de respostas multi-frame e códigos DTC.
- Adicionar freeze-frame e readiness monitors.
- Adicionar gráficos e histórico.
- Investigar CAN-IHS e módulos específicos da Freemont com hardware compatível.
