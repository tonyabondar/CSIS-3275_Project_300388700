<script setup>
import { computed, onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { RefreshCw, Search, X } from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import HomeDepartmentsTable from '@/components/HomeDepartmentsTable.vue';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useHomeStore } from '@/stores/home';

const router = useRouter();
const homeStore = useHomeStore();
const { departments, loading, error } = storeToRefs(homeStore);

const cityFilter = ref('');

const filteredDepartments = computed(() => {
  const prefix = cityFilter.value.trim().toLowerCase();
  if (!prefix) {
    return departments.value;
  }
  return departments.value.filter((dept) =>
    String(dept.city || '')
      .trim()
      .toLowerCase()
      .startsWith(prefix),
  );
});

function clearFilter() {
  cityFilter.value = '';
}

function openDepartmentDetails(dept) {
  router.push({
    name: 'department-details',
    params: { emergencyId: dept.id },
  });
}

onMounted(() => {
  homeStore.loadDepartments();
});
</script>

<template>
  <div class="space-y-6">
    <PanelTitleCard
      title="Emergency Departments"
      subtitle="Current queue lengths and estimated wait times across departments."
    >
      <template #actions>
        <button
          type="button"
          :disabled="loading"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="homeStore.loadDepartments()"
        >
          <RefreshCw
            class="w-3.5 h-3.5 shrink-0"
            :class="{ 'animate-spin': loading }"
            :stroke-width="1.75"
          />
          <span>Refresh</span>
        </button>
      </template>
    </PanelTitleCard>

    <div
      class="bg-white border border-slate-200 rounded-md px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
    >
      <div class="relative w-full sm:max-w-xs">
        <label for="city-prefix-filter" class="sr-only">Filter by city</label>
        <Search
          class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none"
          :stroke-width="1.75"
        />
        <input
          id="city-prefix-filter"
          v-model="cityFilter"
          type="text"
          placeholder="Filter by city prefix..."
          class="w-full h-10 pl-9 pr-9 text-sm rounded-md border border-slate-300 bg-white text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-1 focus-visible:outline-blue-900"
        />
        <button
          v-if="cityFilter"
          type="button"
          aria-label="Clear city filter"
          class="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-700 cursor-pointer"
          @click="clearFilter"
        >
          <X class="w-4 h-4" :stroke-width="1.75" />
        </button>
      </div>

      <span class="text-xs text-slate-500 tabular-nums whitespace-nowrap">
        Showing {{ filteredDepartments.length }} of {{ departments.length }} departments
      </span>
    </div>

    <StateFeedback v-if="loading && !departments.length" state="loading" :rows="5" />

    <StateFeedback
      v-else-if="error && !departments.length"
      state="error"
      title="Failed to load departments"
      :message="error"
      action-label="Retry"
      @action="homeStore.loadDepartments()"
    />

    <StateFeedback
      v-else-if="!departments.length"
      state="empty"
      title="No departments available"
      message="No emergency departments were returned by the server."
      action-label="Refresh"
      @action="homeStore.loadDepartments()"
    />

    <StateFeedback
      v-else-if="!filteredDepartments.length"
      state="empty"
      title="No matching cities"
      :message="`No departments found in cities starting with &quot;${cityFilter.trim()}&quot;.`"
      action-label="Clear Filter"
      @action="clearFilter"
    />

    <HomeDepartmentsTable v-else :items="filteredDepartments" @select="openDepartmentDetails" />
  </div>
</template>
