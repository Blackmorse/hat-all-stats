import { useState, type ReactNode } from 'react';
import ExpandMoreIcon from '@mui/icons-material/ExpandMore';
import SportsSoccerIcon from '@mui/icons-material/SportsSoccer';
import StarBorderIcon from '@mui/icons-material/StarBorder';
import StyleOutlinedIcon from '@mui/icons-material/StyleOutlined';
import PaymentsOutlinedIcon from '@mui/icons-material/PaymentsOutlined';
import {
    Accordion, AccordionDetails, AccordionSummary, Box, Card, CardContent, MenuItem, Stack, TextField, Typography,
} from '@mui/material';
import { useTranslation } from 'react-i18next';
import PlayerRecordCard from '../common/elements/PlayerRecordCard';
import PlayerLink from '../common/links/PlayerLink';
import TeamLink from '../common/links/TeamLink';
import ExecutableComponent from '../common/sections/HookExecutableComponent';
import { getSeriesOverview } from '../rest/clients/LeagueUnitClient';
import type { SeriesOverview, SeriesPlayerStats, SeriesRatedMatch } from '../rest/models/leagueunit/SeriesOverview';
import { toSingleMatch } from '../rest/models/match/SingleMatch';
import type { AvatarPart } from '../rest/models/player/PlayerDetails';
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

function SeasonLeaderCard({ title, icon, player, value, avatar }: {
    title: string; icon: ReactNode; player?: SeriesPlayerStats; value?: string; avatar?: AvatarPart[];
}) {
    const { t } = useTranslation();
    return <PlayerRecordCard title={title} icon={icon} value={value} avatar={avatar}
        playerName={player && <PlayerLink id={player.playerId} text={player.playerName} />}>
        {player ? <dl className="small mb-0">
            <dt>{t('hall_of_fame.last_club')}</dt>
            <dd className="mb-0">
                <TeamLink id={player.teamId} text={player.teamName} forceRefresh />
            </dd>
        </dl>
            : <p className="small text-secondary mb-0">{t('series_overview.no_player')}</p>}
    </PlayerRecordCard>;
}

function OverviewCards({ overview, levelData }: { overview: SeriesOverview; levelData: LeagueUnitLevelDataProps }) {
    const { t, i18n } = useTranslation();
    const numbers = new Intl.NumberFormat(i18n.resolvedLanguage);
    const { roundMatch, topScorer, bestRated, mostCarded, highestPaid, seasonMatch, avatars } = overview;
    const avatarFor = (player?: SeriesPlayerStats) => player && avatars?.[String(player.playerId)];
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
            <Box sx={{ display: 'grid', gap: 2, gridTemplateColumns: { xs: '1fr', sm: 'repeat(2, minmax(0, 1fr))', xl: 'repeat(4, minmax(0, 1fr))' } }}>
                <SeasonLeaderCard title={t('series_overview.top_scorer')} player={topScorer}
                    icon={<SportsSoccerIcon className="text-success" aria-hidden="true" />} avatar={avatarFor(topScorer)}
                    value={topScorer && t('hall_of_fame.goalMachine.value', { value: numbers.format(topScorer.goals) })} />
                <SeasonLeaderCard title={t('series_overview.best_rated')} player={bestRated}
                    icon={<StarBorderIcon className="text-primary" aria-hidden="true" />} avatar={avatarFor(bestRated)}
                    value={bestRated && t('hall_of_fame.starPerformer.value', { value: numbers.format(bestRated.rating / 10) })} />
                <SeasonLeaderCard title={t('series_overview.most_carded')} player={mostCarded}
                    icon={<StyleOutlinedIcon className={mostCarded?.redCards ? 'text-danger' : 'text-warning'} aria-hidden="true" />}
                    avatar={avatarFor(mostCarded)}
                    value={mostCarded && (mostCarded.redCards > 0
                        ? `${t('table.red_cards')}: ${numbers.format(mostCarded.redCards)}`
                        : `${t('table.yellow_cards')}: ${numbers.format(mostCarded.yellowCards)}`)} />
                <SeasonLeaderCard title={t('series_overview.highest_paid')} player={highestPaid}
                    icon={<PaymentsOutlinedIcon className="text-success" aria-hidden="true" />} avatar={avatarFor(highestPaid)}
                    value={highestPaid && `${numbers.format(Math.floor(highestPaid.salary / levelData.currencyRate()))} ${levelData.currency()}`} />
            </Box>
        </Box>

        <Box component="section">
            <Typography component="h2" variant="h6" gutterBottom>{t('series_overview.season_match')}</Typography>
            {seasonMatch ? <Accordion defaultExpanded variant="outlined" disableGutters slotProps={{ transition: { unmountOnExit: true } }}>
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
