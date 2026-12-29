import { useState } from 'react';
import ExpandMoreIcon from '@mui/icons-material/ExpandMore';
import {
    Accordion, AccordionDetails, AccordionSummary, Box, Card, CardContent, MenuItem, Stack, TextField, Typography,
} from '@mui/material';
import { useTranslation } from 'react-i18next';
import PlayerLink from '../common/links/PlayerLink';
import TeamLink from '../common/links/TeamLink';
import ExecutableComponent from '../common/sections/HookExecutableComponent';
import { getSeriesOverview } from '../rest/clients/LeagueUnitClient';
import type { SeriesOverview, SeriesPlayerStats, SeriesRatedMatch } from '../rest/models/leagueunit/SeriesOverview';
import { toSingleMatch } from '../rest/models/match/SingleMatch';
import TeamMatchInfo from '../team/matches/TeamMatchInfo';
import type LeagueUnitLevelDataProps from './LeagueUnitLevelDataProps';

function MatchDetails({ match, seasonOffset }: { match: SeriesRatedMatch; seasonOffset: number }) {
    return <TeamMatchInfo singleMatch={toSingleMatch(match.teamMatch)} hideSimulator context={{
        date: match.matchDate,
        season: match.teamMatch.season + seasonOffset,
        round: match.teamMatch.round,
        isCup: false,
    }} />;
}

function PlayerCard({ title, player, value }: { title: string; player?: SeriesPlayerStats; value?: string }) {
    const { t } = useTranslation();
    return <Card component="article" variant="outlined">
        <CardContent>
            <Typography component="h3" variant="subtitle1" sx={{ fontWeight: 700 }}>{title}</Typography>
            {player ? <>
                <Typography variant="body1" sx={{ fontWeight: 600 }}>
                    <PlayerLink id={player.playerId} text={player.playerName} />
                </Typography>
                <Typography variant="body2">
                    <TeamLink id={player.teamId} text={player.teamName} forceRefresh />
                </Typography>
                <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>{value}</Typography>
            </> : <Typography variant="body2" color="text.secondary">{t('series_overview.no_player')}</Typography>}
        </CardContent>
    </Card>;
}

function OverviewCards({ overview, levelData }: { overview: SeriesOverview; levelData: LeagueUnitLevelDataProps }) {
    const { t, i18n } = useTranslation();
    const numbers = new Intl.NumberFormat(i18n.resolvedLanguage);
    const { roundMatch, topScorer, bestRated, mostCarded, highestPaid, seasonMatch } = overview;
    const hatstatsText = (match: SeriesRatedMatch) =>
        t('series_overview.combined_hatstats', { value: numbers.format(match.combinedHatstats) });

    return <Stack spacing={3}>
        <Card component="section" variant="outlined">
            <CardContent>
                <Stack direction={{ xs: 'column', sm: 'row' }} sx={{ justifyContent: 'space-between', mb: 2 }}>
                    <Typography component="h2" variant="h6">{t('series_overview.round_match')}</Typography>
                    {roundMatch && <Typography color="text.secondary">{hatstatsText(roundMatch)}</Typography>}
                </Stack>
                {roundMatch ? <MatchDetails match={roundMatch} seasonOffset={levelData.seasonOffset()} />
                    : <Typography color="text.secondary">{t('series_overview.no_round_match')}</Typography>}
            </CardContent>
        </Card>

        <Box component="section">
            <Typography component="h2" variant="h6" gutterBottom>{t('series_overview.season_leaders')}</Typography>
            <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, minmax(0, 1fr))', lg: 'repeat(4, minmax(0, 1fr))' } }}>
                <PlayerCard title={t('series_overview.top_scorer')} player={topScorer}
                    value={topScorer && `${t('table.scored')}: ${numbers.format(topScorer.goals)}`} />
                <PlayerCard title={t('series_overview.best_rated')} player={bestRated}
                    value={bestRated && t('hall_of_fame.starPerformer.value', { value: numbers.format(bestRated.rating / 10) })} />
                <PlayerCard title={t('series_overview.most_carded')} player={mostCarded}
                    value={mostCarded && (mostCarded.redCards > 0
                        ? `${t('table.red_cards')}: ${numbers.format(mostCarded.redCards)}`
                        : `${t('table.yellow_cards')}: ${numbers.format(mostCarded.yellowCards)}`)} />
                <PlayerCard title={t('series_overview.highest_paid')} player={highestPaid}
                    value={highestPaid && `${numbers.format(Math.floor(highestPaid.salary / levelData.currencyRate()))} ${levelData.currency()}`} />
            </Box>
        </Box>

        <Box component="section">
            <Typography component="h2" variant="h6" gutterBottom>{t('series_overview.season_match')}</Typography>
            {seasonMatch ? <Accordion variant="outlined" disableGutters slotProps={{ transition: { unmountOnExit: true } }}>
                <AccordionSummary expandIcon={<ExpandMoreIcon />} id="series-season-match-summary" aria-controls="series-season-match-details">
                    <Stack direction={{ xs: 'column', sm: 'row' }} spacing={{ sm: 2 }}
                        sx={{ justifyContent: 'space-between', width: '100%' }}>
                        <Typography>
                            {seasonMatch.teamMatch.homeTeam.teamName} {seasonMatch.teamMatch.homegoals}–{seasonMatch.teamMatch.awayGoals} {seasonMatch.teamMatch.awayTeam.teamName}
                        </Typography>
                        <Typography color="text.secondary">{hatstatsText(seasonMatch)}</Typography>
                    </Stack>
                </AccordionSummary>
                <AccordionDetails><MatchDetails match={seasonMatch} seasonOffset={levelData.seasonOffset()} /></AccordionDetails>
            </Accordion> : <Typography color="text.secondary">{t('club_best_matches.empty')}</Typography>}
        </Box>
    </Stack>;
}

export default function SeriesOverviewPage({ levelData }: { levelData: LeagueUnitLevelDataProps }) {
    const { t } = useTranslation();
    const [season, setSeason] = useState(levelData.currentSeason());
    const leagueUnitId = levelData.leagueUnitId();

    return <Box component="main" sx={{ py: 2 }}>
        <Stack direction="row" spacing={2} sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 2 }}>
            <Typography component="h1" variant="h5">{t('series_overview.title')}</Typography>
            <TextField select size="small" label={t('filter.season')} value={season}
                onChange={event => setSeason(Number(event.target.value))} sx={{ minWidth: 112 }}>
                {levelData.seasons().map(availableSeason =>
                    <MenuItem key={availableSeason} value={availableSeason}>{availableSeason + levelData.seasonOffset()}</MenuItem>
                )}
            </TextField>
        </Stack>
        <Box sx={{ position: 'relative', minHeight: 64 }}>
            <ExecutableComponent key={`${leagueUnitId}:${season}`}
                initialRequest={{ leagueUnitId, season }}
                executeRequest={getSeriesOverview}
                responseToState={response => response}
                content={({ currentState }) => currentState
                    ? <OverviewCards overview={currentState} levelData={levelData} />
                    : <></>} />
        </Box>
    </Box>;
}
