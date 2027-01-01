<script setup>
import { computed } from 'vue'
import { useData } from 'vitepress'
import Icon from './Icon.vue'
import Symbols from './Symbols.vue'
import '../../styles/tokens.css'

defineProps({ panel: { type: String, required: true }, media: Object })
const { frontmatter } = useData()
const home = computed(() => frontmatter.value.home)
const trip = computed(() => home.value.expedition)
const screens = ['map', 'gear', 'summit']
const icons = ['cmd', 'db', 'lang', 'settings', 'clock', 'inject', 'test']
</script>

<template>
  <div class="home">
    <Symbols />
    <section class="hero">
      <div class="scenery"></div>
      <div class="wrap intro">
        <h1>
          <svg class="mark" aria-hidden="true" viewBox="18 31.85 223 153.65">
            <path
              d="M18 185.5V183.63L82.73 31.85L125.84 132.89L127.23 133.52L126.1 134.33L104.23 185.5Z"
              fill="#617ce6"
            />
            <path
              d="M126.84 133.52L127.88 132.78L172.75 31.85L241 185.5H150.38L127.58 134.31Z"
              fill="#5f7ce8"
            /></svg
          ><svg class="word" aria-hidden="true" viewBox="0 0 176 34">
            <g fill="currentColor" fill-rule="evenodd">
              <g transform="translate(-54.67 -202) scale(1)">
                <path
                  d="M54.67 202H64.33V225.83H69V202H79V228.4L75.3 235.33H54.67ZM81 211.4H89V227.82H95.9L94.3 234.6H81ZM96.4 211.4H113V218.33H108.6V234.6H101V218.33H96.4ZM113.82 211.4H127.6V218.18H124.6V227.82H127.6V234.6H114V227.82H117.4V218.18H113.82Z"
                />
              </g>
              <g transform="translate(75.38 0) scale(1)">
                <path d="M0 0H26L23.2 9.45H17V33.33H7.25V9.45H0Z" />
              </g>
              <g transform="translate(99.68 0) scale(1)">
                <path
                  d="M2.8 9.4H16.8L19.5 14.4V27.75L16.9 32.6H2.65L0 27.75V14.4ZM7.63 16.15V25.84H11.87V16.15Z"
                />
              </g>
              <g transform="translate(121.35 0) scale(1)">
                <path
                  d="M2.8 9.4H16.8L19.5 14.4V27.75L16.9 32.6H2.65L0 27.75V14.4ZM7.63 16.15V25.84H11.87V16.15Z"
                />
              </g>
              <g transform="translate(62 -202) scale(1)">
                <path d="M81 211.4H89V227.82H95.9L94.3 234.6H81Z" />
              </g>
              <g transform="translate(-29.2 -202) scale(1)">
                <path
                  d="M191.08 211.4H205V217.6H195.68V219.62L205 221.42V229.71L202.75 234.6H189.56L187.9 227.95H198V226.46L188.4 224.52V216.5Z"
                />
              </g>
            </g></svg
          ><span class="sr">UltiTools</span>
        </h1>
        <p>{{ home.intro }}</p>
        <div class="actions">
          <a
            v-for="([label, href], i) in home.actions"
            :key="href"
            class="cta"
            :href="href"
            ><Icon :name="i ? 'plug' : 'box'" />{{ label }}<Icon name="go"
          /></a>
        </div>
      </div>
    </section>
    <section class="wrap example">
      <div class="shop">
        <div class="editor">
          <div class="codebar">
            <Icon name="file" /><a class="filename" :href="home.shop.href"
              >PlayerShop.java <Icon name="out" /></a
            ><span>Java</span>
          </div>
          <slot />
        </div>
        <figure class="shot">
          <figcaption class="codebar">
            <Icon name="screen" />{{ home.shop.title }}<span>/shop</span>
          </figcaption>
          <img
            :src="panel"
            :alt="home.shop.alt"
            width="1046"
            height="500"
          />
          <p>{{ home.shop.summary }}</p>
        </figure>
      </div>
      <div class="after">
        <div>
          <h2><code>/shop</code> · {{ home.shop.title }}</h2>
          <p>{{ home.shop.overview }}</p>
          <a class="more" :href="home.shop.href"
            >{{ home.shop.source }} <Icon name="out"
          /></a>
        </div>
        <dl>
          <div
            v-for="[term, description, href] in home.shop.details"
            :key="term"
          >
            <dt>
              <a :href="href">{{ term }} →</a>
            </dt>
            <dd>{{ description }}</dd>
          </div>
        </dl>
      </div>
    </section>
    <section v-if="trip" class="expedition">
      <div class="wrap">
        <header>
          <h2>{{ trip.title }}</h2>
          <code>/expedition</code>
          <a class="more" :href="home.ui.href">
            {{ home.ui.title }} <small>{{ home.experimental }}</small><Icon name="go" />
          </a>
        </header>
        <p>{{ trip.summary }}</p>
      </div>
      <div class="panels">
        <a v-for="([name, alt], i) in trip.panels" :key="name" :href="media[screens[i]]" target="_self">
          <img :src="media[screens[i]]" :alt="alt" width="960" height="540" loading="lazy" />
          <span><b>0{{ i + 1 }}</b>{{ name }}<Icon name="out" /></span>
        </a>
      </div>
      <div class="wrap camp-code">
        <div class="editor">
          <div class="codebar">
            <Icon name="file" />ExpeditionPages.java<span>Java</span>
          </div>
          <slot name="camps" />
        </div>
        <div>
          <p>{{ trip.code }}</p>
          <p>{{ home.ui.summary }}</p>
          <div class="refs">
            <a class="more" :href="trip.href">{{ trip.source }}<Icon name="out" /></a>
            <a class="more" :href="home.more[1]">{{ home.more[0] }}<Icon name="go" /></a>
          </div>
        </div>
        <video v-if="media.video" :src="media.video" :poster="media.map"
          :aria-label="trip.video" width="960" height="540" controls muted
          playsinline preload="none">{{ trip.video }}</video>
      </div>
    </section>
    <section v-if="home.cases" class="wrap cases">
      <h2>{{ home.examples }}</h2>
      <div class="examples">
        <article v-for="item in home.cases" :key="item.id">
          <h3>
            <a :href="item.href">{{ item.title }}<Icon name="go" /></a>
            <small v-if="item.experimental">{{ home.experimental }}</small>
          </h3>
          <p>{{ item.summary }}</p>
          <div class="sample editor" :class="item.id">
            <slot :name="item.id" />
            <div class="result">
              <img v-if="media[item.id]" :src="media[item.id]" :alt="item.result"
                :width="item.width"
                :height="item.height" loading="lazy" />
              <div v-else-if="item.id === 'transfer'">
                <strong>{{ item.result }}</strong>
                <div v-for="[name, amount] in item.balances" :key="name">
                  {{ name }} <b>{{ amount }}</b>
                </div>
              </div>
              <div v-else>
                <strong>JUnit</strong>
                <code><template v-for="(stat, i) in item.result.split(', ')" :key="stat">{{ i ? ', ' : '' }}<span>{{ stat }}</span></template></code>
              </div>
            </div>
          </div>
        </article>
      </div>
    </section>
    <section class="wrap guides">
      <h2>{{ home.guides }}</h2>
      <nav class="entries" :aria-label="home.guides">
        <a v-for="(entry, i) in home.entries" :key="entry.href" :href="entry.href">
          <Icon :name="icons[i]" />{{ entry.title }}
          <small v-if="entry.experimental">{{ home.experimental }}</small>
        </a>
      </nav>
    </section>
    <section class="setup">
      <div class="wrap">
        <h2>{{ home.setup }}</h2>
        <p>{{ home.dependencies }}</p>
        <div class="ways">
          <article v-for="(way, i) in home.ways" :key="way">
            <h3><Icon :name="i ? 'plug' : 'box'" />{{ way }}</h3>
            <slot :name="i ? 'plugin' : 'module'" />
            <a class="more" :href="home.actions[i][1]"
              >{{ home.actions[i][0] }} <Icon name="go"
            /></a>
          </article>
        </div>
      </div>
    </section>
  </div>
</template>
<style scoped src="./home.css"></style>
<style>
.VPHome:has(.home) {
  margin-bottom: 0;
}
</style>
