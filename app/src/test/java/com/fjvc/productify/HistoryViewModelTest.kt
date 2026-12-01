package com.fjvc.productify

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.fjvc.productify.HistoryListItem.DateItem
import com.fjvc.productify.HistoryListItem.TaskItem
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Testes do HistoryViewModel com um CompletedTaskDao falso:
 * - groupedCompletedTasks: lista do ecrã Histórico, com cabeçalhos "Hoje", "Ontem" ou a data;
 * - tasksPerDay: valores do gráfico de barras dos últimos 7 dias (chave = dia da semana abreviado).
 *
 * O ViewModel usa a hora real; os testes fixam a língua (pt-PT) e o fuso (Europe/Lisbon)
 * e criam as datas a partir do dia de hoje.
 */
class HistoryViewModelTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** DAO em memória que se comporta como o Room: a lista observável vem ordenada da mais recente para a mais antiga. */
    private class FakeCompletedTaskDao(initial: List<CompletedTask> = emptyList()) : CompletedTaskDao {
        private val stored = initial.toMutableList()
        private val live = MutableLiveData<List<CompletedTask>>()
        val deleted = mutableListOf<CompletedTask>()
        var clearHistoryCalls = 0

        init {
            publish()
        }

        private fun publish() {
            live.value = stored.sortedByDescending { it.completionDate }
        }

        fun emit(tasks: List<CompletedTask>) {
            stored.clear()
            stored.addAll(tasks)
            publish()
        }

        override suspend fun insert(completedTask: CompletedTask) {
            stored.removeAll { it.id == completedTask.id }
            stored.add(completedTask)
            publish()
        }

        override suspend fun delete(completedTask: CompletedTask) {
            deleted += completedTask
            stored.removeAll { it.id == completedTask.id }
            publish()
        }

        override suspend fun clearHistory() {
            clearHistoryCalls++
            stored.clear()
            publish()
        }

        override fun getAllCompletedTasks(): LiveData<List<CompletedTask>> = live
    }

    private lateinit var originalLocale: Locale
    private lateinit var originalTimeZone: TimeZone

    @Before
    fun fixLocaleAndTimeZone() {
        originalLocale = Locale.getDefault()
        originalTimeZone = TimeZone.getDefault()
        Locale.setDefault(Locale.forLanguageTag("pt-PT"))
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Lisbon"))
    }

    @After
    fun restoreLocaleAndTimeZone() {
        Locale.setDefault(originalLocale)
        TimeZone.setDefault(originalTimeZone)
    }

    // ---------- Ajudas ----------

    /** Hoje (ou há [daysAgo] dias) à hora indicada; horas fixas evitam depender da hora a que o teste corre. */
    private fun daysAgoAt(daysAgo: Int, hour: Int): Long =
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun dateAt(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.timeInMillis

    private fun completed(id: String, at: Long) = CompletedTask(id = id, title = "Tarefa $id", completionDate = at)

    /** Rótulo do gráfico para há [daysAgo] dias, no mesmo formato que o TaskHistoryActivity procura no mapa. */
    private fun weekdayLabel(daysAgo: Int): String =
        SimpleDateFormat("EEE", Locale.getDefault()).format(daysAgoAt(daysAgo, 12))

    /** Cria o ViewModel e observa a lista, como faz o TaskHistoryActivity (sem observador, a MediatorLiveData não calcula). */
    private fun createViewModel(dao: FakeCompletedTaskDao): HistoryViewModel =
        HistoryViewModel(dao).also { it.groupedCompletedTasks.observeForever(Observer { }) }

    private fun HistoryViewModel.items(): List<HistoryListItem> = groupedCompletedTasks.value!!

    private fun HistoryViewModel.chart(): Map<String, Int> = tasksPerDay.value!!

    // ---------- Lista agrupada por dia ----------

    @Test
    fun historico_vazio_nao_tem_cabecalhos_nem_tarefas() {
        val viewModel = createViewModel(FakeCompletedTaskDao())

        assertThat(viewModel.items()).isEmpty()
    }

    @Test
    fun tarefas_de_hoje_ficam_sob_o_cabecalho_Hoje() {
        val task = completed("a", daysAgoAt(0, 9))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem("Hoje"), TaskItem(task)).inOrder()
    }

    @Test
    fun tarefas_de_ontem_ficam_sob_o_cabecalho_Ontem() {
        val task = completed("a", daysAgoAt(1, 23))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem("Ontem"), TaskItem(task)).inOrder()
    }

    @Test
    fun tarefas_mais_antigas_tem_a_data_por_extenso_como_cabecalho() {
        val task = completed("a", dateAt(2026, Calendar.MARCH, 15))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(task)))

        assertThat(viewModel.items()).containsExactly(DateItem("15 março 2026"), TaskItem(task)).inOrder()
    }

    @Test
    fun historico_agrupa_por_dia_da_tarefa_mais_recente_para_a_mais_antiga() {
        val todayMorning = completed("hoje-manha", daysAgoAt(0, 9))
        val todayEvening = completed("hoje-noite", daysAgoAt(0, 18))
        val yesterday = completed("ontem", daysAgoAt(1, 12))
        val march = completed("marco", dateAt(2026, Calendar.MARCH, 15))
        val dao = FakeCompletedTaskDao(listOf(march, todayMorning, yesterday, todayEvening))

        val viewModel = createViewModel(dao)

        assertThat(viewModel.items()).containsExactly(
            DateItem("Hoje"), TaskItem(todayEvening), TaskItem(todayMorning),
            DateItem("Ontem"), TaskItem(yesterday),
            DateItem("15 março 2026"), TaskItem(march)
        ).inOrder()
    }

    @Test
    fun dias_diferentes_com_o_mesmo_dia_do_mes_tem_cabecalhos_diferentes() {
        val march = completed("marco", dateAt(2026, Calendar.MARCH, 15))
        val april = completed("abril", dateAt(2026, Calendar.APRIL, 15))

        val viewModel = createViewModel(FakeCompletedTaskDao(listOf(march, april)))

        assertThat(viewModel.items().filterIsInstance<DateItem>().map { it.date })
            .containsExactly("15 abril 2026", "15 março 2026").inOrder()
    }

    // ---------- Gráfico: tarefas por dia (últimos 7 dias) ----------

    @Test
    fun grafico_tem_os_ultimos_7_dias_a_zero_sem_tarefas() {
        val viewModel = createViewModel(FakeCompletedTaskDao())

        val chart = viewModel.chart()

        assertThat(chart.keys).containsExactlyElementsIn((6 downTo 0).map { weekdayLabel(it) }).inOrder()
        assertThat(chart.values.toSet()).containsExactly(0)
    }

    @Test
    fun grafico_conta_as_tarefas_de_cada_um_dos_ultimos_7_dias() {
        val dao = FakeCompletedTaskDao(
            listOf(
                completed("a", daysAgoAt(0, 9)),
                completed("b", daysAgoAt(0, 18)),
                completed("c", daysAgoAt(3, 12)),
                completed("d", daysAgoAt(6, 12))
            )
        )

        val chart = createViewModel(dao).chart()

        assertThat(chart[weekdayLabel(0)]).isEqualTo(2)
        assertThat(chart[weekdayLabel(3)]).isEqualTo(1)
        assertThat(chart[weekdayLabel(6)]).isEqualTo(1)
        assertThat(chart.values.sum()).isEqualTo(4)
    }

    @Test
    fun tarefas_com_mais_de_7_dias_nao_contam_para_o_grafico() {
        // Há 7 e há 14 dias foi o mesmo dia da semana que hoje, mas fora da janela do gráfico
        val dao = FakeCompletedTaskDao(
            listOf(
                completed("hoje", daysAgoAt(0, 12)),
                completed("ha-7-dias", daysAgoAt(7, 12)),
                completed("ha-14-dias", daysAgoAt(14, 12))
            )
        )

        val chart = createViewModel(dao).chart()

        assertThat(chart[weekdayLabel(0)]).isEqualTo(1)
        assertThat(chart.values.sum()).isEqualTo(1)
    }

    // ---------- Ações e atualizações ----------

    @Test
    fun lista_e_grafico_atualizam_quando_o_dao_emite_novas_tarefas() {
        val dao = FakeCompletedTaskDao()
        val viewModel = createViewModel(dao)
        assertThat(viewModel.items()).isEmpty()

        val task = completed("a", daysAgoAt(0, 10))
        dao.emit(listOf(task))

        assertThat(viewModel.items()).containsExactly(DateItem("Hoje"), TaskItem(task)).inOrder()
        assertThat(viewModel.chart()[weekdayLabel(0)]).isEqualTo(1)
    }

    @Test
    fun apagar_do_historico_apaga_essa_tarefa_no_dao_e_atualiza_a_lista() = runTest {
        val keep = completed("fica", daysAgoAt(0, 9))
        val remove = completed("sai", daysAgoAt(0, 18))
        val dao = FakeCompletedTaskDao(listOf(keep, remove))
        val viewModel = createViewModel(dao)

        viewModel.deleteFromHistory(remove)

        assertThat(dao.deleted).containsExactly(remove)
        assertThat(viewModel.items()).containsExactly(DateItem("Hoje"), TaskItem(keep)).inOrder()
    }

    @Test
    fun ultima_tarefa_de_um_dia_apagada_remove_tambem_o_cabecalho() = runTest {
        val today = completed("hoje", daysAgoAt(0, 9))
        val yesterday = completed("ontem", daysAgoAt(1, 9))
        val dao = FakeCompletedTaskDao(listOf(today, yesterday))
        val viewModel = createViewModel(dao)

        viewModel.deleteFromHistory(yesterday)

        assertThat(viewModel.items()).containsExactly(DateItem("Hoje"), TaskItem(today)).inOrder()
    }

    @Test
    fun limpar_historico_esvazia_a_lista_e_poe_o_grafico_a_zero() = runTest {
        val dao = FakeCompletedTaskDao(listOf(completed("a", daysAgoAt(0, 9)), completed("b", daysAgoAt(2, 9))))
        val viewModel = createViewModel(dao)

        viewModel.clearHistory()

        assertThat(dao.clearHistoryCalls).isEqualTo(1)
        assertThat(viewModel.items()).isEmpty()
        assertThat(viewModel.chart().values.toSet()).containsExactly(0)
    }
}
