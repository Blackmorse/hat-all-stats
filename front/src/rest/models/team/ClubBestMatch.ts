import type TeamMatch from '../match/TeamMatch';
import type { MatchLogos } from '../match/SingleMatch';

export default interface ClubBestMatch {
    category: 'bestMatch' | 'strongestOpponent' | 'surprisingWin';
    value: number;
    isCup: boolean;
    matchDate: string;
    teamMatch: TeamMatch;
    homeStars?: number;
    awayStars?: number;
    logos?: MatchLogos;
}
