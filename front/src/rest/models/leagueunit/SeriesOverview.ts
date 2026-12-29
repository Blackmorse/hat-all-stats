import type TeamMatch from '../match/TeamMatch';
import type { AvatarPart } from '../player/PlayerDetails';

export interface SeriesRatedMatch {
    combinedHatstats: number;
    matchDate: string;
    teamMatch: TeamMatch;
}

export interface SeriesPlayerStats {
    playerId: number;
    playerName: string;
    teamId: number;
    teamName: string;
    goals: number;
    rating: number;
    redCards: number;
    yellowCards: number;
    salary: number;
}

export interface SeriesPlayerRankings {
    topScorer: SeriesPlayerStats[];
    bestRated: SeriesPlayerStats[];
    mostCarded: SeriesPlayerStats[];
    highestPaid: SeriesPlayerStats[];
}

export interface SeriesOverview {
    roundMatch?: SeriesRatedMatch;
    topScorer?: SeriesPlayerStats;
    bestRated?: SeriesPlayerStats;
    mostCarded?: SeriesPlayerStats;
    highestPaid?: SeriesPlayerStats;
    seasonMatch?: SeriesRatedMatch;
    seasonRankings?: SeriesPlayerRankings;
    latestRoundRankings?: { round: number; players: SeriesPlayerRankings };
    avatars?: Record<string, AvatarPart[]>;
}
