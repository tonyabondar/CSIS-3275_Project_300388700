<script setup>
import { ChevronRight } from 'lucide-vue-next';

defineProps({
  items: {
    type: Array,
    required: true,
  },
});

const emit = defineEmits(['select']);

function formatDetail(item) {
  const details = [];
  if (item.code) {
    details.push(String(item.code));
  }
  if (item.description) {
    details.push(String(item.description));
  }
  if (item.address) {
    details.push(String(item.address));
  }
  return details.join(' · ');
}
</script>

<template>
  <div class="bg-white border border-slate-200 rounded-md overflow-hidden">
    <div
      class="px-6 py-3 bg-slate-50 border-b border-slate-200 grid grid-cols-[72px_1fr_auto] items-center gap-4 text-xs font-medium text-slate-500"
    >
      <span>ID</span>
      <span>Department</span>
      <span class="text-right">Queue</span>
    </div>

    <div class="divide-y divide-slate-200">
      <button
        v-for="item in items"
        :key="item.id"
        type="button"
        class="w-full text-left px-6 py-4 grid grid-cols-[72px_1fr_auto] items-center gap-4 hover:bg-slate-50 transition-colors duration-150 cursor-pointer focus-visible:outline-2 focus-visible:outline-inset focus-visible:outline-blue-900"
        @click="emit('select', item)"
      >
        <span class="font-mono text-sm text-slate-500 tabular-nums">
          {{ item.id }}
        </span>

        <div class="min-w-0">
          <span class="block text-sm font-medium text-slate-900 truncate">
            {{ item.name }}
          </span>
          <span v-if="formatDetail(item)" class="mt-0.5 block text-xs text-slate-500 truncate">
            {{ formatDetail(item) }}
          </span>
        </div>

        <span
          class="inline-flex items-center gap-1.5 text-xs font-medium text-slate-700 whitespace-nowrap shrink-0"
        >
          <span>View Queue</span>
          <ChevronRight class="w-4 h-4 text-slate-400 shrink-0" :stroke-width="1.75" />
        </span>
      </button>
    </div>
  </div>
</template>
