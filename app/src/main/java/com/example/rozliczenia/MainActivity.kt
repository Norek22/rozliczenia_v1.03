package com.example.rozliczenia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val person: String,
    val title: String,
    val amount: Double,
    val monthKey: String,
    val date: String
)

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE monthKey = :monthKey ORDER BY id DESC")
    fun getExpensesForMonth(monthKey: String): Flow<List<Expense>>

    @Insert
    suspend fun insert(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Query("DELETE FROM expenses WHERE monthKey = :monthKey")
    suspend fun clearMonth(monthKey: String)
}

@Database(entities = [Expense::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rozliczenia_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDatabase.getDatabase(this).expenseDao()

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF0F172A),
                    surface = Color(0xFF1E293B),
                    primary = Color(0xFF10B981)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RozliczeniaApp(dao)
                }
            }
        }
    }
}

@Composable
fun RozliczeniaApp(dao: ExpenseDao) {
    val scope = rememberCoroutineScope()
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    val monthKey = currentMonth.toString()

    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("LLLL yyyy", Locale("pl", "PL"))
    }

    val expenses by dao.getExpensesForMonth(monthKey).collectAsState(initial = emptyList())

    val sumMama = expenses.filter { it.person == "Mama" }.sumOf { it.amount }
    val sumTata = expenses.filter { it.person == "Tata" }.sumOf { it.amount }

    var selectedPerson by remember { mutableStateOf("Mama") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val colorMama = Color(0xFFEC4899)
    val colorTata = Color(0xFF3B82F6)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .systemBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Poprzedni", tint = Color.White)
            }
            Text(
                text = currentMonth.format(monthFormatter),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Następny", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryCard(
                label = "Mama do zwrotu",
                amount = sumMama,
                accentColor = colorMama,
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                label = "Tata do zwrotu",
                amount = sumTata,
                accentColor = colorTata,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PersonButton(
                        text = "Mama",
                        selected = selectedPerson == "Mama",
                        color = colorMama,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedPerson = "Mama" }
                    )
                    PersonButton(
                        text = "Tata",
                        selected = selectedPerson == "Tata",
                        color = colorTata,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedPerson = "Tata" }
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Co kupiłeś?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Kwota (zł)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val parsed = amountText.replace(",", ".").toDoubleOrNull()
                        if (title.isNotBlank() && parsed != null && parsed > 0) {
                            scope.launch {
                                dao.insert(
                                    Expense(
                                        person = selectedPerson,
                                        title = title.trim(),
                                        amount = parsed,
                                        monthKey = monthKey,
                                        date = LocalDate.now().toString()
                                    )
                                )
                            }
                            title = ""
                            amountText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Dodaj wydatek", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Historia w miesiącu", fontWeight = FontWeight.Bold, color = Color.White)
            if (expenses.isNotEmpty()) {
                TextButton(onClick = { showClearDialog = true }) {
                    Text("Wyczyść miesiąc", color = Color(0xFF94A3B8))
                }
            }
        }

        if (expenses.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("Brak wpisów w tym miesiącu.", color = Color(0xFF94A3B8))
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(expenses, key = { it.id }) { item ->
                    ExpenseRow(
                        expense = item,
                        badgeColor = if (item.person == "Mama") colorMama else colorTata,
                        onDelete = { scope.launch { dao.delete(item) } }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Wyczyścić miesiąc?") },
            text = { Text("Wszystkie wpisy z tego miesiąca zostaną trwale usunięte.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { dao.clearMonth(monthKey) }
                    showClearDialog = false
                }) { Text("Usuń", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
fun SummaryCard(label: String, amount: Double, accentColor: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(accentColor))
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, fontSize = 12.sp, color = Color(0xFF94A3B8))
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatPLN(amount),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@Composable
fun PersonButton(text: String, selected: Boolean, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) color else Color(0xFF0F172A),
            contentColor = if (selected) Color.White else Color(0xFF94A3B8)
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.height(42.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ExpenseRow(expense: Expense, badgeColor: Color, onDelete: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = expense.title.ifBlank { "(brak nazwy)" },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(badgeColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = expense.person,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(expense.date, fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
            }
            Text(
                text = formatPLN(expense.amount),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Usuń", tint = Color(0xFFEF4444))
            }
        }
    }
}

fun formatPLN(value: Double): String {
    return String.format(Locale("pl", "PL"), "%.2f zł", value)
}
