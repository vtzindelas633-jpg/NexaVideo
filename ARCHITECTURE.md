# Integração do NexaVideo

O pacote base é `app.nexavideo`. `domain/Contracts.kt` é a fronteira para o catálogo. `network.YouTube` implementa Catalog e usa authentication.Session e settings.Settings. Hilt injeta esses serviços e library.Library no MainViewModel. Cada tela mantém a paginação de sua consulta. A troca de consulta cancela a leitura em andamento. Mutações exigem gesto e autorização explícitos e não devem ser repetidas automaticamente.

- Android cuida de library, database e settings. Library expõe recent, searches, notes, collect, note, position, progress e search.
- Segurança mantém authentication e os documentos legais.
- YouTube mantém network e player/Player.kt.
- DevOps mantém Gradle e .github.
- Design mantém designsystem, recursos visuais e ícone. Contratos Compose no pacote designsystem
  - NexaTheme(prefs: Prefs, content: @Composable () -> Unit)
  - Dock(index: Int, select: (Int) -> Unit) com Início, Busca, Curtos, NexaAI e Biblioteca. Índice -1 fora dessas telas.
  - Header(title: String, back: (() -> Unit)?, profile: () -> Unit, settings: () -> Unit)
  - CardVideo(item: Item, compact: Boolean, saver: Boolean, click: () -> Unit)
  - LoadingCards() em coluna não rolável
  - Intro() exibida por 800 ms
- IA mantém ai.Assistant(library: Library, interests: String, search: (String) -> Unit, catalog: Catalog, open: (Item) -> Unit).
- Desempenho mantém performance, perfis e cache Coil.
- QA mantém testes em src/test e src/androidTest.
- A integração principal mantém a Activity, Manifest, navegação, ViewModel, telas de conteúdo, perfil, ações e documentação de instalação.
