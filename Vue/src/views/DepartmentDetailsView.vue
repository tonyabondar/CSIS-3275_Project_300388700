<script setup>
import { computed, onMounted, watch } from 'vue';
import { storeToRefs } from 'pinia';
import { ArrowLeft, ExternalLink, MapPin, RefreshCw } from 'lucide-vue-next';
import { RouterLink } from 'vue-router';
import PanelTitleCard from '@/components/PanelTitleCard.vue';
import StateFeedback from '@/components/StateFeedback.vue';
import { useHomeStore } from '@/stores/home';

const props = defineProps({
  emergencyId: {
    type: [String, Number],
    required: true,
  },
});

const homeStore = useHomeStore();
const { loading, error } = storeToRefs(homeStore);

const department = computed(() => homeStore.getDepartmentById(props.emergencyId));

const hasCoordinates = computed(
  () =>
    department.value !== null &&
    department.value.latitude !== null &&
    department.value.longitude !== null,
);

const googleMapsLink = computed(() => {
  if (!hasCoordinates.value) {
    return '';
  }
  const lat = department.value.latitude;
  const lng = department.value.longitude;
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${lat},${lng}`)}`;
});

const openStreetMapEmbedUrl = computed(() => {
  if (!hasCoordinates.value) {
    return '';
  }
  const lat = Number(department.value.latitude);
  const lng = Number(department.value.longitude);
  const delta = 0.006;
  const bbox = `${lng - delta},${lat - delta},${lng + delta},${lat + delta}`;
  return `https://www.openstreetmap.org/export/embed.html?bbox=${encodeURIComponent(bbox)}&layer=mapnik&marker=${encodeURIComponent(`${lat},${lng}`)}`;
});

const formattedWaitTime = computed(() => {
  const minutes = department.value?.estimatedMinutes;
  if (minutes === null || minutes === undefined || Number.isNaN(Number(minutes))) {
    return '—';
  }
  return `${Math.round(Number(minutes))} min`;
});

function refreshDetails() {
  homeStore.loadDepartmentById(props.emergencyId);
}

watch(
  () => props.emergencyId,
  (newId) => {
    homeStore.loadDepartmentById(newId);
  },
);

onMounted(() => {
  homeStore.loadDepartmentById(props.emergencyId);
});
</script>

<template>
  <div class="space-y-6">
    <div>
      <RouterLink
        to="/"
        class="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-slate-900 transition-colors duration-150 whitespace-nowrap focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-blue-900"
      >
        <ArrowLeft class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
        <span>Back to Departments</span>
      </RouterLink>
    </div>

    <PanelTitleCard
      :title="department ? department.name : `Department #${emergencyId}`"
      :subtitle="department?.city ? `${department.city} · Department ID: ${emergencyId}` : ''"
    >
      <template #actions>
        <button
          type="button"
          :disabled="loading"
          class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 disabled:opacity-50 transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
          @click="refreshDetails"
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

    <StateFeedback v-if="loading && !department" state="loading" :rows="4" />

    <StateFeedback
      v-else-if="error && !department"
      state="error"
      title="Failed to load department details"
      :message="error"
      action-label="Retry"
      @action="refreshDetails"
    />

    <template v-else-if="department">
      <div class="bg-white border border-slate-200 rounded-md p-6 md:p-8">
        <dl class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
          <div>
            <dt class="text-xs text-slate-500">Department Name</dt>
            <dd class="mt-1 text-base font-semibold text-slate-900">
              {{ department.name }}
            </dd>
          </div>
          <div>
            <dt class="text-xs text-slate-500">City</dt>
            <dd class="mt-1 text-base text-slate-900">
              {{ department.city || '—' }}
            </dd>
          </div>
          <div>
            <dt class="text-xs text-slate-500">Address</dt>
            <dd class="mt-1 text-base text-slate-900">
              {{ department.address || '—' }}
            </dd>
          </div>
          <div>
            <dt class="text-xs text-slate-500">Current Queue Length</dt>
            <dd class="mt-1 font-mono text-2xl font-semibold text-slate-900 tabular-nums">
              {{ department.queueLength ?? '—' }}
            </dd>
          </div>
          <div>
            <dt class="text-xs text-slate-500">Estimated Wait Time</dt>
            <dd class="mt-1 font-mono text-2xl font-semibold text-slate-900 tabular-nums">
              {{ formattedWaitTime }}
            </dd>
            <p
              v-if="department.averageMinutes !== null && department.averageMinutes !== undefined"
              class="mt-1 text-xs text-slate-500 tabular-nums"
            >
              Avg {{ department.averageMinutes }} min per patient
            </p>
          </div>
          <div>
            <dt class="text-xs text-slate-500">Coordinates</dt>
            <dd class="mt-1 font-mono text-sm text-slate-900 tabular-nums">
              <template v-if="hasCoordinates">
                {{ department.latitude }}, {{ department.longitude }}
              </template>
              <template v-else>—</template>
            </dd>
          </div>
        </dl>
      </div>

      <section class="bg-white border border-slate-200 rounded-md p-6 md:p-8 space-y-4">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
          <div class="flex items-center gap-2">
            <MapPin class="w-4 h-4 text-slate-700 shrink-0" :stroke-width="1.75" />
            <h2 class="font-display text-base font-semibold text-slate-900">Map Location</h2>
          </div>

          <a
            v-if="hasCoordinates"
            :href="googleMapsLink"
            target="_blank"
            rel="noopener noreferrer"
            class="inline-flex items-center gap-2 px-4 py-2 min-h-[40px] text-xs font-medium rounded-md border border-slate-300 bg-white text-slate-900 hover:bg-slate-100 hover:border-slate-400 transition-colors duration-150 whitespace-nowrap shrink-0"
          >
            <span>Open in Google Maps</span>
            <ExternalLink class="w-3.5 h-3.5 shrink-0" :stroke-width="1.75" />
          </a>
        </div>

        <div v-if="hasCoordinates" class="space-y-3">
          <div class="border border-slate-200 rounded-md overflow-hidden bg-slate-50">
            <iframe
              :title="`Map location for ${department.name}`"
              :src="openStreetMapEmbedUrl"
              class="w-full h-[360px] border-0 block"
              loading="lazy"
              referrerpolicy="no-referrer-when-downgrade"
            />
          </div>
          <p class="font-mono text-xs text-slate-500 tabular-nums">
            Latitude: {{ department.latitude }} · Longitude: {{ department.longitude }}
          </p>
        </div>

        <div v-else class="border border-slate-200 rounded-md bg-slate-50 px-6 py-10 text-center">
          <p class="text-sm text-slate-600">
            Geographic coordinates are not provided for this department.
          </p>
        </div>
      </section>
    </template>
  </div>
</template>
