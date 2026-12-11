<script setup>
import { ArrowRight } from 'lucide-vue-next';
import { useRouter } from 'vue-router';

const props = defineProps({
  title: {
    type: String,
    required: true,
  },
  subtitle: {
    type: String,
    default: '',
  },
  to: {
    type: String,
    required: true,
  },
});

const router = useRouter();

function navigate() {
  router.push(props.to);
}
</script>

<template>
  <button
    type="button"
    class="group text-left bg-white border border-slate-300 rounded-md p-6 min-h-[140px] flex flex-col justify-between transition-colors duration-150 hover:border-slate-900 hover:bg-slate-900 hover:text-white cursor-pointer focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-900"
    @click="navigate"
  >
    <div class="flex items-center justify-between gap-4 w-full">
      <span class="text-slate-700 group-hover:text-white transition-colors duration-150 shrink-0">
        <slot name="icon" />
      </span>
      <ArrowRight
        class="w-4 h-4 text-slate-400 group-hover:text-white group-hover:translate-x-0.5 transition-all duration-150 shrink-0"
        :stroke-width="1.75"
      />
    </div>
    <div class="mt-6">
      <span class="block font-display text-lg font-semibold tracking-tight">
        {{ title }}
      </span>
      <span
        v-if="subtitle"
        class="mt-1 block text-sm text-slate-500 group-hover:text-slate-300 transition-colors duration-150"
      >
        {{ subtitle }}
      </span>
    </div>
  </button>
</template>
