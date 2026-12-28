# Productify

[![Android CI](https://github.com/Fabio-Costa11/Productify-App/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/Fabio-Costa11/Productify-App/actions/workflows/android.yml)

App Android de produtividade para gerir tarefas, acompanhar hábitos e manter o foco, com privacidade total: sem conta, sem anúncios e com os dados guardados só no telemóvel. Desenvolvida em Kotlin, com interface em XML (View Binding) e Material 3.

[![Disponível no Google Play](https://img.shields.io/badge/Google_Play-Disponível-414141?style=for-the-badge&logo=google-play&logoColor=white)](https://play.google.com/store/apps/details?id=com.fjvc.productify)

📲 **[Instalar no Google Play](https://play.google.com/store/apps/details?id=com.fjvc.productify)** · 📥 [APK nas Releases](https://github.com/Fabio-Costa11/Productify-App/releases/latest) (Android 8.0 ou superior)

> 🇬🇧 **In English:** Productify is an Android app for managing tasks and tracking daily habits, built in Kotlin with an XML (View Binding) UI. It uses MVVM, Room, Hilt, Navigation and coroutines, with reminders via AlarmManager, a statistics screen with habit streaks, a "Today" home-screen widget, JSON backup and CSV export, and Material 3 with dynamic colours. All data stays on the device: no account, no ads. The UI is available in Portuguese and English. It has 246 automated tests (192 JVM unit tests and 54 instrumented tests, including a Room schema migration test), and GitHub Actions runs them all on every push, with the instrumented tests on an Android 14 emulator. It is published on [Google Play](https://play.google.com/store/apps/details?id=com.fjvc.productify), and an APK is also available under [Releases](https://github.com/Fabio-Costa11/Productify-App/releases/latest).

## Capturas de ecrã

<p>
  <img src="docs/screenshots/1-tarefas.png" width="200" alt="Lista de tarefas com prioridades, categorias e prazos">
  <img src="docs/screenshots/2-habitos.png" width="200" alt="Hábitos com progresso, sequências e semana atual">
  <img src="docs/screenshots/3-estatisticas.png" width="200" alt="Estatísticas: resumo de hoje e gráfico dos últimos 7 dias">
  <img src="docs/screenshots/4-foco.png" width="200" alt="Temporizador de foco associado a uma tarefa">
</p>

As capturas são geradas no emulador pelo workflow **Capturas para a loja**, com dados de demonstração; as versões em tamanho real (português e inglês) estão em [`docs/play-store/screenshots`](docs/play-store/screenshots).

## Funcionalidades

**Tarefas**
- Criar, editar e apagar tarefas, com prioridade, prazo e categoria.
- Lembrete por notificação antes do prazo.
- Ordenar por prioridade, prazo ou data de criação.
- Filtrar por prioridade.
- Histórico de tarefas concluídas, agrupado por data.
- Temporizador de foco associado a uma tarefa.

**Hábitos**
- Hábitos do tipo sim/não ou quantitativos, com objetivo.
- Frequência diária ou semanal.
- Check-in e ecrã de detalhe com calendário.
- Sequência atual e melhor sequência; nos hábitos semanais conta semanas seguidas.

**Estatísticas**
- Resumo de hoje: tarefas concluídas, hábitos cumpridos e dias perfeitos seguidos.
- Gráfico das tarefas concluídas nos últimos 7 dias e total das últimas 4 semanas.
- Por hábito: sequência atual, melhor sequência e taxa de cumprimento.

**Widget "Hoje"**
- Tarefas do dia e em atraso no ecrã inicial, ordenadas por prioridade.
- Concluir uma tarefa ou criar uma nova sem abrir a app.

**Os seus dados**
- Cópia de segurança em JSON e importação com confirmação (Definições > Dados).
- Exportação das tarefas para CSV, pronta a abrir no Excel.

**Geral**
- Categorias personalizáveis.
- Tema claro, escuro ou automático, com Material 3 e cores do sistema (Material You) no Android 12+.
- Ecrã de boas-vindas na primeira utilização.
- Interface em português e inglês.
- Dados guardados no dispositivo, sem conta nem internet.

## Tecnologias

| Área | Bibliotecas |
| :--- | :--- |
| Linguagem | Kotlin, coroutines |
| Interface | XML, View Binding, Material 3, Navigation Component, ViewPager2, widget com RemoteViews |
| Arquitetura | MVVM (ViewModel, LiveData, Repository) |
| Injeção de dependências | Hilt |
| Base de dados | Room |
| Notificações | AlarmManager, BroadcastReceiver |
| Outras | Material CalendarView, MPAndroidChart, Gson, SplashScreen API |

`minSdk 26`, `targetSdk 36`.

## Estrutura

Todo o código está no pacote `com.fjvc.productify`:

- **Entidades e DAOs Room:** `Task`, `Habit`, `Category`, `CompletedTask` e os respetivos `*Dao`, `AppDatabase`, `Converters`
- **Repositório e ViewModels:** `HabitsRepository`, `TaskViewModel`, `HabitViewModel`, `CategoryViewModel`, `HistoryViewModel`
- **Ecrãs:** `MainActivity`, `TasksFragment`, `HabitsFragment`, `CategoriesFragment`, `SettingsFragment` e as atividades de adicionar e editar
- **Injeção:** `DatabaseModule` (Hilt)
- **Notificações:** `NotificationScheduler`, `NotificationReceiver`

## Como correr

1. Clona o repositório.
2. Abre a pasta no Android Studio (versão recente, com JDK 17).
3. Espera pela sincronização do Gradle.
4. Corre a configuração `app` num emulador ou dispositivo com Android 8.0 ou superior.

## Limitações e próximos passos

**Testes automáticos**

O GitHub Actions corre todos os testes em cada push e pull request para `main`: os unitários na JVM e os instrumentados num emulador Android 14.

- **Com testes unitários** (JVM, 192 testes, `./gradlew testDebugUnitTest`): cálculo das sequências de hábitos (incluindo viragens de mês e de ano bissexto), `HabitsRepository` (check-in e progresso), `Converters` do Room, filtro e ordenação de tarefas, `TaskViewModel` (lista com filtro e ordenação; adicionar, editar e concluir tarefas, incluindo os alarmes que agenda ou cancela, com DAOs e AlarmManager falsos), `HistoryViewModel` (histórico agrupado por dia e gráfico dos últimos 7 dias), `TimerViewModel` (temporizador de foco com tempo virtual, incluindo o estado recuperado depois de a app ser fechada pelo sistema) e `TaskReminders` (hora dos lembretes e reagendamento depois de reiniciar o telemóvel, com um AlarmManager falso).
- **Com testes instrumentados** (emulador ou dispositivo, 54 testes, `./gradlew connectedDebugAndroidTest`): os quatro DAOs do Room numa base de dados em memória, incluindo a ligação entre tarefas e categorias, e a migração da base de dados da versão 3 para a 4 (a versão 3 é criada a partir do esquema exportado e o resultado é comparado com o esquema exportado da versão 4).
- **Esquema da base de dados:** o Room exporta um JSON por versão para `app/schemas`, que fica no repositório. O CI falha se uma entidade mudar e o JSON guardado deixar de corresponder; ao mudar uma entidade, sobe-se a versão em `AppDatabase`, escreve-se a migração e guarda-se o JSON novo.
- **Ainda sem testes:** interface (Activities, Fragments, adapters), `HabitViewModel` e `CategoryViewModel`, e as partes das notificações que falam com o Android (`NotificationScheduler`, `NotificationReceiver`, `BootReceiver`).

**Outras limitações**

- As migrações 1→2 e 2→3 não têm teste: os esquemas das versões 1 e 2 nunca foram exportados. O da versão 3 foi gerado a partir do último commit com essa versão.
- Planeado: exportar e importar dados e mais estatísticas de hábitos.

## Autor

Fábio Costa · [GitHub](https://github.com/Fabio-Costa11) · [LinkedIn](https://www.linkedin.com/in/junioc88)
