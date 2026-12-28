import { useEffect, useState } from 'react';
import { getMatchStars, type MatchStars } from '../../rest/clients/MatchStatsClient';

interface MatchIds {
    matchId?: number;
    homeTeamId: number;
    awayTeamId: number;
}

export function useMatchStars({ matchId, homeTeamId, awayTeamId }: MatchIds, enabled: boolean, includeLogos: boolean) {
    const key = enabled && matchId && homeTeamId > 0 && awayTeamId > 0
        ? `${matchId}:${homeTeamId}:${awayTeamId}:${includeLogos}` : undefined;
    const [result, setResult] = useState<{ key: string; stars: MatchStars }>();

    useEffect(() => {
        if (!key || !matchId) return;
        const controller = new AbortController();
        getMatchStars(matchId, homeTeamId, awayTeamId, includeLogos, controller.signal).then(
            stars => { if (!controller.signal.aborted) setResult({ key, stars }); },
            () => { if (!controller.signal.aborted) setResult({ key, stars: {} }); },
        );
        return () => controller.abort();
    }, [key, matchId, homeTeamId, awayTeamId, includeLogos]);

    return result && result.key === key ? result.stars : undefined;
}
