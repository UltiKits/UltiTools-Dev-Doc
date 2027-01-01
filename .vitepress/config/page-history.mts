import { execFile } from 'node:child_process'
import { readFile } from 'node:fs/promises'
import path from 'node:path'
import { promisify } from 'node:util'

const run = promisify(execFile)

export interface PageCommit {
    hash: string
    /** Committer date in milliseconds. */
    time: number
    subject: string
}

/**
 * Up to three recent commits of each page, as `git log -3 -- <file>` reports it.
 *
 * A page has no commit here when any date would be wrong:
 * - the clone is shallow, where Git attributes every file to the oldest commit
 *   it has (scripts/restore-git-history.mjs completes the history first);
 * - the file is not tracked, as with the injected snapshot pages;
 * - the file is tracked but was deleted or renamed in the working tree;
 * - the page's main text is included from the framework JAR at build time, so
 *   the file's own commit does not say when that text changed.
 */
export function createPageHistory(root: string) {
    const git = async (...args: string[]) => (await run('git', args, { cwd: root, maxBuffer: 16 * 1024 * 1024 })).stdout
    const commits = new Map<string, Promise<PageCommit[]>>()
    let complete: Promise<boolean> | undefined

    const isComplete = () => complete ??= git('rev-parse', '--is-shallow-repository')
        .then((out) => out.trim() === 'false', () => false)

    async function read(file: string): Promise<PageCommit[]> {
        if (!await isComplete()) return []
        const source = await readFile(path.join(root, file), 'utf8').catch((error) => {
            if (error.code === 'ENOENT') return undefined
            throw error
        })
        if (source === undefined || source.includes('/.framework-bundle/')) return []
        const log = await git('log', '-3', '--format=%ct%x00%H%x00%s', '--', file)
        return log.trimEnd().split('\n').filter(Boolean).map(line => {
            const [seconds, hash, subject] = line.split('\0')
            return { hash, time: Number(seconds) * 1000, subject }
        })
    }

    /** `file` is relative to the repository root, with forward slashes. */
    function recent(file: string) {
        let commit = commits.get(file)
        if (!commit) commits.set(file, commit = read(file))
        return commit
    }

    /** Every tracked page under `dir` that has a commit. */
    async function allPageCommits(dir: string) {
        if (!await isComplete()) return []
        const files = (await git('ls-files', '-z', '--', `${dir}/*.md`)).split('\0').filter(Boolean)
        const found: { file: string, commit: PageCommit }[] = []
        // One at a time: about 200 short git calls take roughly a second.
        for (const file of files) {
            for (const commit of await recent(file)) found.push({ file, commit })
        }
        return found
    }

    return { pageCommit: async (file: string) => (await recent(file))[0], allPageCommits }
}

export const pageHistory = createPageHistory(process.cwd())
