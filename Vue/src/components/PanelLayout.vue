<script setup>
import AppFooter from '@/components/AppFooter.vue';
import AppHeader from '@/components/AppHeader.vue';
</script>

<template>
  <div class="min-h-screen flex flex-col bg-slate-50 text-slate-900">
    <AppHeader />

    <main class="flex-1 w-full max-w-[1200px] mx-auto px-6 py-12 md:py-16">
      <slot />
    </main>

    <AppFooter />
  </div>
</template>
