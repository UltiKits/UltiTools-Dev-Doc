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
 * The last commit of each page, as `git log -1 -- <file>` reports it.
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
    const commits = new Map<string, Promise<PageCommit | undefined>>()
    let complete: Promise<boolean> | undefined

    const isComplete = () => complete ??= git('rev-parse', '--is-shallow-repository')
        .then((out) => out.trim() === 'false', () => false)

    async function read(file: string): Promise<PageCommit | undefined> {
        if (!await isComplete()) return undefined
        const source = await readFile(path.join(root, file), 'utf8').catch((error) => {
            if (error.code === 'ENOENT') return undefined
            throw error
        })
        if (source === undefined || source.includes('/.framework-bundle/')) return undefined
        const [seconds, hash, subject] = (await git('log', '-1', '--format=%ct%x00%H%x00%s', '--', file)).trim().split('\0')
        return hash ? { hash, time: Number(seconds) * 1000, subject } : undefined
    }

    /** `file` is relative to the repository root, with forward slashes. */
    function pageCommit(file: string) {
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
            const commit = await pageCommit(file)
            if (commit) found.push({ file, commit })
        }
        return found
    }

    return { pageCommit, allPageCommits }
}

export const pageHistory = createPageHistory(process.cwd())
