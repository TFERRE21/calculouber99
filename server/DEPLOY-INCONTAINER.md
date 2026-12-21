# InContainer — configuração existente
Python 3.13.0, raiz do repositório, branch main, build pip install -r requirements.txt, execução python app.py, porta interna 5000, externa 5003. O entrypoint respeita PORT se fornecida, com padrão 5000. PUBLIC_URL padrão https://rotabr.vps11710.panel.icontainer.work. Pagamentos externos desabilitados por padrão. Verifique /health após redeploy. O banco usa /data se gravável, ou instance/ para teste; não cadastrar usuários reais sem volume persistente confirmado. Credenciais Resend e Stripe devem ser configuradas privadamente antes do uso comercial.


## Ativação de pagamentos Pedal Brasil (4.5)
Verifique o volume persistente /data e backups, HTTPS em PUBLIC_URL, as credenciais Stripe no gerenciador de variáveis da VPS e o preço recorrente exclusivo PEDAL_PRICE_ID (BRL 30 por mês). Não reutilize o preço antigo do RotaBR. Configure e valide a assinatura e o portal no modo de teste antes de habilitar cobranças em produção. Somente após validar o checkout, a consulta do plano e o retorno do navegador, configure ENABLE_EXTERNAL_BILLING=true e ENABLE_PEDAL=true na instância pretendida. Não publicar cobrança externa para compras digitais na Google Play sem adequação às regras do canal. Verifique /health depois do redeploy. O app não ativa assinatura localmente.
O novo backend de fotos é necessário para selecionar e salvar fotos mesmo antes de preencher o perfil de comunidade. Teste as operações image, portrait e dashboard autenticadas depois do redeploy, preservando o banco de dados.


## Persistência de contas e sessões (4.7)
O SQLite guarda usuários, sessões, grupos e rankings. O diretório instance/ é provisório. Não redeploy em produção com volume ausente: faça backup consistente do banco atual (SQLite .backup, com serviço em manutenção), valide integrity_check, configure o volume /data persistente no painel e copie a base existente integralmente antes de reiniciar com ROTABR_DB=/data/rotabr.sqlite3. Valide /readiness: persistent_path deve ser true. Confirme login de uma conta de teste antes e após um redeploy; não apague a base anterior antes de confirmar a migração. O app mantém o token criptografado pelo Android Keystore, sem gravar senha. Sessões válidas de e-mail confirmado renovam por 30 dias de atividade; logout e redefinição de senha revogam o token.


## Ranking e publicidade (4.8)
Rankings mensais mostram todo perfil que autorizou participação, inclusive com zero quilômetros, sem misturar modalidades. A atualização do backend é indispensável. A classificação não cria usuários fictícios.
Configuração opcional PEDAL_ADS_JSON no servidor: objeto JSON com as chaves home, ranking e history; cada campanha tem title, body e url HTTPS. Exemplo: {"home":{"title":"Oficina parceira","body":"Conheça os serviços","url":"https://example.com"}}. Deixe {} para manter apenas o espaço reservado. Nenhum SDK publicitário ou rastreamento está ativo. URLs só são abertas após o usuário tocar e confirmar.
Antes de habilitar a assinatura, confirme a migração do volume persistente, configuração do webhook e validação de todo o fluxo em sandbox. O preço atual é R$ 30 mensais. Não liberar pagamento sem armazenamento e confirmação seguros; revise a adequação fiscal antes de habilitar Stripe Tax e as regras do canal de distribuição.
