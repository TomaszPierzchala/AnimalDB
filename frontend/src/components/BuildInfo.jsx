export default function BuildInfo() {
    const commitDate = new Date(__GIT_COMMIT_DATE__)
        .toISOString()
        .slice(0, 16)
        .replace('T', ' ');

    return (
        <footer className="build-info">
            Build: {__GIT_COMMIT_HASH__} · {commitDate} UTC
        </footer>
    );
}