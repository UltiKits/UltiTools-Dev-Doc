import { onContentUpdated } from 'vitepress'
import { onMounted, onUnmounted } from 'vue'

export function useArticleTables() {
    let observer: ResizeObserver | undefined
    function observeTables() {
        observer?.disconnect()
        observer = new ResizeObserver(entries => {
            for (const { target } of entries) {
                const box = target.closest('.table-scroll')
                if (!box) continue
                if (box.scrollWidth > box.clientWidth) {
                    box.setAttribute('tabindex', '0')
                } else {
                    box.removeAttribute('tabindex')
                }
            }
        })
        // The table can resize independently when fonts or images load.
        document.querySelectorAll('main .vp-doc .table-scroll').forEach(box => {
            observer?.observe(box)
            const table = box.querySelector('table')
            if (table) observer?.observe(table)
        })
    }
    onMounted(observeTables)
    onContentUpdated(observeTables)
    onUnmounted(() => observer?.disconnect())
}
