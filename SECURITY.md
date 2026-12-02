# Segurança e publicação
O APK anterior foi assinado com chave de teste. A versão de produção exige chave privada permanente sob controle do proprietário.
1. Gere uma chave local com keytool -genkeypair -v -keystore calcula-release.jks -alias calcula -keyalg RSA -keysize 2048 -validity 10000.
2. Guarde a chave e senhas em backup privado. Nunca faça commit.
3. No GitHub Settings > Secrets and variables > Actions, crie ANDROID_KEYSTORE_BASE64 (base64 do arquivo), ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS e ANDROID_KEY_PASSWORD.
4. Execute manualmente Actions > Android APK > Run workflow para gerar o APK assinado e SHA256SUMS.
5. Registre identidade e pacote br.com.calculouber99 em https://developer.android.com/developer-verification/guides. Não desative Play Protect. Uma assinatura release não garante aprovação.
6. Um APK assinado com nova chave não atualiza a instalação debug; exporte dados antes de desinstalar a versão de teste.
O serviço de acessibilidade é opcional, não executa cliques nem transmite dados e não é ferramenta para pessoas com deficiência. A leitura é limitada aos dois pacotes de motorista previstos. A política de privacidade deve refletir qualquer integração futura de pagamentos.
