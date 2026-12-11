<script setup>
import { ChevronRight } from 'lucide-vue-next';

defineProps({
  items: {
    type: Array,
    required: true,
  },
});

const emit = defineEmits(['select']);

function formatWaitTime(minutes) {
  if (minutes === null || minutes === undefined || Number.isNaN(Number(minutes))) {
    return '—';
  }
  return `${Math.round(Number(minutes))} min`;
}
</script>

<template>
  <div class="bg-white border border-slate-200 rounded-md overflow-hidden">
    <div class="overflow-x-auto">
      <table class="w-full border-collapse text-left">
        <thead>
          <tr class="bg-slate-50 border-b border-slate-200">
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              Department
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500 whitespace-nowrap">
              City
            </th>
            <th
              scope="col"
              class="px-5 py-3 text-xs font-medium text-slate-500 text-right whitespace-nowrap"
            >
              Queue Length
            </th>
            <th
              scope="col"
              class="px-5 py-3 text-xs font-medium text-slate-500 text-right whitespace-nowrap"
            >
              Estimated Wait
            </th>
            <th scope="col" class="px-5 py-3 text-xs font-medium text-slate-500">
              <span class="sr-only">Details</span>
            </th>
          </tr>
        </thead>
        <tbody class="divide-y divide-slate-200">
          <tr
            v-for="dept in items"
            :key="dept.id"
            role="button"
            tabindex="0"
            class="h-12 hover:bg-slate-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-inset focus-visible:outline-blue-900"
            @click="emit('select', dept)"
            @keydown.enter.prevent="emit('select', dept)"
            @keydown.space.prevent="emit('select', dept)"
          >
            <td class="px-5 py-3 text-sm font-medium text-slate-900 whitespace-nowrap">
              {{ dept.name }}
            </td>
            <td class="px-5 py-3 text-sm text-slate-600 whitespace-nowrap">
              {{ dept.city || '—' }}
            </td>
            <td
              class="px-5 py-3 text-sm font-mono tabular-nums text-right text-slate-900 whitespace-nowrap"
            >
              {{ dept.queueLength ?? '—' }}
            </td>
            <td
              class="px-5 py-3 text-sm font-mono tabular-nums text-right text-slate-900 whitespace-nowrap"
            >
              {{ formatWaitTime(dept.estimatedMinutes) }}
            </td>
            <td class="px-5 py-3 text-right whitespace-nowrap">
              <ChevronRight
                class="w-4 h-4 text-slate-400 inline-block shrink-0"
                :stroke-width="1.75"
              />
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </div>
</template>
