# Productify

App Android de produtividade para gerir tarefas e acompanhar hábitos diários. Desenvolvida em Kotlin, com interface em XML (View Binding).

## Capturas de ecrã

<p>
  <img src="docs/screenshots/tarefas.png" width="200" alt="Lista de tarefas com prioridades, categorias e prazos">
  <img src="docs/screenshots/habitos.png" width="200" alt="Lista de hábitos com progresso e check-ins">
  <img src="docs/screenshots/habito-detalhe.png" width="200" alt="Detalhe de um hábito com sequências e calendário">
  <img src="docs/screenshots/tema-escuro.png" width="200" alt="Lista de tarefas em tema escuro">
</p>
<img src="docs/screenshots/tablet.png" width="420" alt="Ecrã de tarefas em tablet, interface em inglês">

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

**Geral**
- Categorias personalizáveis.
- Tema claro e escuro.
- Interface em português e inglês.
- Dados guardados no dispositivo, sem conta nem internet.

## Tecnologias

| Área | Bibliotecas |
| :--- | :--- |
| Linguagem | Kotlin, coroutines |
| Interface | XML, View Binding, Material Components, Navigation Component |
| Arquitetura | MVVM (ViewModel, LiveData, Repository) |
| Injeção de dependências | Hilt |
| Base de dados | Room |
| Notificações | AlarmManager, BroadcastReceiver |
| Outras | Material CalendarView, SplashScreen API |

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

- Ainda não tem testes automáticos (só os exemplos gerados pelo Android Studio).
- A base de dados não exporta o esquema (`exportSchema = false`), o que dificulta migrações futuras.
- Planeado: exportar e importar dados e mais estatísticas de hábitos.

## Autor

Fábio Costa · [GitHub](https://github.com/Fabio-Costa11) · [LinkedIn](https://www.linkedin.com/in/junioc88)
