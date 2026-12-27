package com.cambuzz.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cambuzz.app.AppViewModel
import com.cambuzz.app.data.Post

@Composable
fun EventsScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    val now = System.currentTimeMillis()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val all = state.posts.filter { it.kind == "Events" && !it.privateGroup }
    val tags = listOf("All", "Mine") + all.map { it.tag }.distinct()
    val list = all.filter { it.eventStatus(now) == vm.eventView }
        .filter { p ->
            when (filter) {
                "All" -> true
                "Mine" -> p.owner == state.me || vm.hasMark(p.id, "going")
                else -> p.tag == filter
            }
        }
        .filter { query.isBlank() || "${it.title} ${it.body} ${it.tag} ${it.place}".lowercase().contains(query.trim().lowercase()) }
        .sortedWith(if (vm.eventView == "Past") compareByDescending { it.start } else compareBy { it.start })

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Events", style = MaterialTheme.typography.headlineMedium)
                PrimaryButton("Add event", onClick = { vm.compose("Events") })
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Upcoming", "Live now", "Past", "Cancelled").forEach { v ->
                    Chip(v, vm.eventView == v, onClick = { vm.eventView = v })
                }
            }
        }
        item { SearchBox(query, { query = it }, "Search Events") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t -> Chip(t, filter == t, onClick = { filter = t }) }
            }
        }
        if (list.isEmpty()) {
            item { EmptyState("No ${vm.eventView.lowercase()} events here yet.") }
        } else {
            items(list, key = { it.id }) { p -> PostCard(vm, p) }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun ClubsScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("All") }
    val all = state.posts.filter { it.kind == "Clubs" && !it.privateGroup }
    val tags = listOf("All", "Mine") + all.map { it.tag }.distinct()
    val list = all.filter {
        query.isBlank() || "${it.title} ${it.body} ${it.tag} ${it.place}".lowercase().contains(query.trim().lowercase())
    }.filter {
        when (filter) {
            "All" -> true
            "Mine" -> it.owner == state.me || vm.hasMark(it.id, "join")
            else -> it.tag == filter
        }
    }
    val mine = list.filter { vm.joined(it) }
    val discover = list.filter { !vm.joined(it) }

    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Clubs", style = MaterialTheme.typography.headlineMedium)
                PrimaryButton("Start club", onClick = { vm.compose("Clubs") })
            }
        }
        item { SearchBox(query, { query = it }, "Search Clubs") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t -> Chip(t, filter == t, onClick = { filter = t }) }
            }
        }
        if (mine.isNotEmpty()) {
            item { SectionHeading("Your clubs") }
            items(mine, key = { "mine-" + it.id }) { p -> PostCard(vm, p, compact = true) }
        }
        item { SectionHeading("Discover clubs") }
        if (discover.isEmpty()) item { EmptyState("No other clubs match yet.") }
        items(discover, key = { "discover-" + it.id }) { p -> PostCard(vm, p, compact = true) }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
fun MarketScreen(vm: AppViewModel) {
    val state = vm.state ?: return
    var query by remember { mutableStateOf("") }
    var availableOnly by remember { mutableStateOf(false) }
    var listingFilter by remember { mutableStateOf("All") }
    val all = state.posts.filter { it.kind == "Market" && !it.privateGroup }
    val mode = vm.marketMode
    val list = all.filter { p ->
        when (mode) {
            "Sell" -> p.owner == state.me
            "Requests" -> state.requests.any { it.postId == p.id }
            "Wanted" -> p.owner != state.me && p.iv("listingType") == "Wanted"
            else -> p.owner != state.me && p.iv("listingType") != "Wanted"
        }
    }.filter { p ->
        (!availableOnly || (p.iv("status") ?: "Available") == "Available") &&
            (listingFilter == "All" || (p.iv("listingType") ?: "Selling") == listingFilter) &&
            (query.isBlank() || "${p.title} ${p.body} ${p.tag} ${p.place}".lowercase().contains(query.trim().lowercase()))
    }.let { items ->
        when (vm.marketSort) {
            "Oldest" -> items.sortedBy { it.created }
            "Price low to high" -> items.sortedWith(compareBy({ it.iv("price").isNullOrEmpty() }, { it.iv("price")?.toDoubleOrNull() ?: 0.0 }))
            "Price high to low" -> items.sortedWith(compareBy({ it.iv("price").isNullOrEmpty() }, { -(it.iv("price")?.toDoubleOrNull() ?: 0.0) }))
            else -> items.sortedByDescending { it.created }
        }
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Marketplace", style = MaterialTheme.typography.headlineMedium)
                PrimaryButton("List item", onClick = { vm.compose("Market") })
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Buy", "Wanted", "Sell", "Requests").forEach { m ->
                    Chip(m, mode == m, onClick = { vm.changeMarketMode(m) })
                }
            }
        }
        item { SearchBox(query, { query = it }, "Search Marketplace") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("All", "Selling", "Renting", "Service", "Wanted").forEach { t ->
                    Chip(t, listingFilter == t, onClick = { listingFilter = t })
                }
                Chip(if (availableOnly) "Available only ✓" else "Available only", availableOnly, onClick = { availableOnly = !availableOnly })
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Newest", "Oldest", "Price low to high", "Price high to low").forEach { s ->
                    Chip(s, vm.marketSort == s, onClick = { vm.marketSort = s })
                }
            }
        }
        if (list.isEmpty()) {
            item {
                EmptyState(
                    when (mode) {
                        "Sell" -> "You have no listings yet. List an item for your campus."
                        "Requests" -> "No requests on your listings yet."
                        else -> "No listings here yet."
                    }
                )
            }
        } else {
            items(list, key = { it.id }) { p -> PostCard(vm, p) }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

private val Post.postId: String get() = id
