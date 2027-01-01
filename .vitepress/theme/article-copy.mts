import { onMounted, onUnmounted } from 'vue'

// VitePress normalizes whitespace and shell prompts before copying. Keep the
// example verbatim and leave it selected if the clipboard is unavailable.
export function useArticleCopy() {
    const timers = new WeakMap<Element, number>()
    async function copy(event: MouseEvent) {
        const button = event.target
        if (!(button instanceof Element && button.matches('main .vp-doc button.copy'))) return
        const code = button.parentElement?.querySelector('pre code')
        if (!code) return
        event.stopPropagation()
        clearTimeout(timers.get(button))
        button.classList.remove('copied')
        try {
            await navigator.clipboard.writeText(code.textContent ?? '')
            button.classList.add('copied')
            timers.set(button, window.setTimeout(() => button.classList.remove('copied'), 1300))
        } catch {
            window.getSelection()?.selectAllChildren(code)
        }
    }
    onMounted(() => document.addEventListener('click', copy))
    onUnmounted(() => document.removeEventListener('click', copy))
}
