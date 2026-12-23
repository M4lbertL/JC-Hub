# Optional Microsoft Azure Korean pronunciation assessment

The live website is static. Free browser speech recognition and local recording do not require Azure. Recognition compares the transcript with the expected Hangul, ignoring punctuation and spacing. It is not a pronunciation score.

For genuine assessment, deploy azure-assessment-worker.mjs as a **separate** Cloudflare Worker in your own account or equivalent compatible Worker hosting. Do not add the subscription key to GitHub Pages or the client. This integration uses Microsoft's short-audio REST API; clips are limited to 25 seconds in the client, 30 seconds at the endpoint.

1. Create an Azure Speech resource in a supported commercial Azure region. Obtain its resource name and Speech subscription key. Check current pricing and configure your Azure budget/limits.
2. Configure the Worker with these variables/secrets: AZURE_SPEECH_RESOURCE (resource name), AZURE_SPEECH_KEY (secret), ACCESS_TOKEN (a long random secret you create), ALLOWED_ORIGIN (exact origin of the deployed GitHub Pages site (for example, https://YOUR_USERNAME.github.io)). Configure Worker rate limits and monitoring to protect your Azure quota.
3. Deploy the Worker. The endpoint is its HTTPS URL followed by /assess.
4. In Speaking Studio > Engine settings, enter that endpoint and the private ACCESS_TOKEN (not the Azure key). Select Azure pronunciation assessment, record a phrase, then stop. The token is kept only in page memory, so reconnect after refreshing.
5. For GitHub Pages, change ALLOWED_ORIGIN to the exact Pages origin when you deploy the website there. Keep the Worker and key private.

Assessment scores are supplied by Azure, not calculated by Journey Studio. Korean ko-KR supports accuracy, fluency, completeness, and miscue assessment. Prosody and content scoring are not supported for Korean in this API. The Worker returns word-level results when available. No audio is retained by the app; the remote service may process the submitted recording under its policies. Browser speech recognition also may use a browser provider's servers.

The integration is provided but not authenticated or live-tested: provisioning an Azure subscription and Worker account is required. It will report errors rather than manufacture scores.
Microsoft docs:
https://learn.microsoft.com/en-us/azure/ai-services/speech-service/language-support?tabs=pronunciation-assessment
https://learn.microsoft.com/en-us/azure/ai-services/speech-service/rest-speech-to-text-short
