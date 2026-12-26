import { Box, Chip, Stack, Tooltip, Typography } from '@mui/material';
import TableChartOutlinedIcon from '@mui/icons-material/TableChartOutlined';
import type { ReactElement } from 'react';
import { Card } from 'react-bootstrap';
import { Trans, useTranslation } from 'react-i18next';
import Mappings from '../../common/enums/Mappings';
import DivisionLevelLink from '../../common/links/DivisionLevelLink';
import LeagueLink from '../../common/links/LeagueLink';
import type RankingParameters from '../../common/ranking/RankingParameters';
import RankingParametersProvider from '../../common/ranking/RankingParametersProvider';
import ExecutableComponent from '../../common/sections/HookExecutableComponent';
import { getTeamOverviewHeader } from '../../rest/clients/TeamStatsClient';
import { type default as HeaderData, type RoundPosition, type TeamFormMatch } from '../../rest/models/team/TeamOverviewHeader';
import { StatsTypeEnum } from '../../rest/models/StatisticsParameters';
import TeamLevelDataProps from '../TeamLevelDataProps';
import TeamHatstatsPreview from './TeamHatstatsPreview';

const rankingPreviewChipSx = {
    cursor: 'help',
    '&:hover, &:focus-within': { boxShadow: 'inset 0 0 0 1px currentColor' },
};

function FormResult({ match }: { match: TeamFormMatch }) {
    const { t } = useTranslation();
    const result = match.goalsFor > match.goalsAgainst ? 'win' :
        match.goalsFor < match.goalsAgainst ? 'loss' : 'draw';
    const label = t('team_header.match_result', {
        result: t(`team_header.${result}`),
        opponent: match.opponent,
        goalsFor: match.goalsFor,
        goalsAgainst: match.goalsAgainst,
    });
    const params = new URLSearchParams({ matchID: String(match.matchId), SourceSystem: match.sourceSystem });
    return <Tooltip title={label}>
        <Chip
            component="a"
            clickable
            href={`https://www.hattrick.org/Club/Matches/Match.aspx?${params}`}
            aria-label={label}
            color={result === 'win' ? 'success' : result === 'loss' ? 'error' : 'default'}
            label={t(`team_header.${result}_short`)}
        />
    </Tooltip>;
}

function RankingsLink({ leagueId, divisionLevel, ranking, snapshot, text }: {
    leagueId: number;
    divisionLevel?: number;
    ranking: RankingParameters;
    snapshot: RoundPosition;
    text: string;
}) {
    const link = {
        page: ranking.page,
        text,
        className: 'text-reset',
        queryParams: {
            sortingField: ranking.sortingField,
            statType: Mappings.statsTypeMappings.getKey(StatsTypeEnum.ROUND),
            selectedRow: snapshot.position - 1,
            season: snapshot.season,
            round: snapshot.round,
        },
    };
    return divisionLevel === undefined
        ? <LeagueLink id={leagueId} {...link} />
        : <DivisionLevelLink leagueId={leagueId} divisionLevel={divisionLevel} {...link} />;
}

function RankingPreview({ team, snapshot, divisionLevel, children }: {
    team: TeamLevelDataProps;
    snapshot: RoundPosition;
    divisionLevel?: number;
    children: ReactElement;
}) {
    return <Tooltip
        describeChild
        placement="bottom-start"
        enterDelay={300}
        slotProps={{ tooltip: { sx: {
            p: 0, width: 'min(680px, calc(100vw - 32px))', maxWidth: 'none', boxSizing: 'border-box',
            bgcolor: 'background.paper', color: 'text.primary', boxShadow: 6,
            border: 1, borderColor: 'divider',
        } } }}
        title={<TeamHatstatsPreview
            key={`${team.teamId()}-${divisionLevel}-${snapshot.season}-${snapshot.round}-${snapshot.position}`}
            team={team} snapshot={snapshot} divisionLevel={divisionLevel}
        />}
    >{children}</Tooltip>;
}

export default function TeamOverviewHeader({ team }: { team: TeamLevelDataProps }) {
    const { t, i18n } = useTranslation();
    const locale = i18n.resolvedLanguage;
    const numberFormat = new Intl.NumberFormat(locale);
    const metricList = new Intl.ListFormat(locale, { type: 'unit' });
    const hatstats = RankingParametersProvider.HATSTATS();
    const rankText = (position: number, percent?: number) => {
        const rank = `#${numberFormat.format(position)}`;
        return percent === undefined ? rank : t('team_header.rank_percentile', {
            rank, percent: numberFormat.format(percent),
        });
    };

    const content = (
        <ExecutableComponent<number, HeaderData, HeaderData | undefined>
            key={team.teamId()}
            initialRequest={team.teamId()}
            executeRequest={getTeamOverviewHeader}
            responseToState={header => header}
            content={({ currentState: header }) => {
                const rankings = header?.rankings;
                const previous = rankings?.previousCountryHatstats;
                const change = rankings && previous ? previous.position - rankings.countryHatstatsPosition : 0;
                const countryRank = rankings && { ...rankings, position: rankings.countryHatstatsPosition };
                const divisionRank = rankings?.divisionHatstatsPosition !== undefined
                    ? { ...rankings, position: rankings.divisionHatstatsPosition } : undefined;
                return <Stack spacing={1.5}>
                    {rankings && countryRank && <Box>
                        <Typography variant="caption" color="text.secondary">
                            {t('team_header.snapshot', { season: rankings.season + team.seasonOffset(), round: rankings.round })}
                        </Typography>
                        <Stack direction="row" useFlexGap sx={{
                            mt: 0.5,
                            flexWrap: 'wrap',
                            gap: 1,
                            '& .MuiChip-root': { height: 'auto', minHeight: 32, maxWidth: '100%' },
                            '& .MuiChip-label': { whiteSpace: 'normal', py: 0.5 },
                        }}>
                            <RankingPreview team={team} snapshot={countryRank}>
                                <Chip color="success" icon={<TableChartOutlinedIcon />} sx={rankingPreviewChipSx} label={<>
                                    <Trans i18nKey="team_header.country_hatstats" values={{ country: team.leagueName() }}
                                        components={{ rank: <RankingsLink
                                            leagueId={team.leagueId()}
                                            ranking={hatstats}
                                            snapshot={countryRank}
                                            text={rankText(countryRank.position, rankings.countryHatstatsPercent)}
                                        /> }} />
                                    {previous && change !== 0 && <> (<RankingsLink
                                        leagueId={team.leagueId()}
                                        ranking={hatstats}
                                        snapshot={previous}
                                        text={t(change > 0 ? 'team_header.rank_up' : 'team_header.rank_down', {
                                            places: numberFormat.format(Math.abs(change)),
                                        })}
                                    />)</>}
                                </>} />
                            </RankingPreview>
                            {divisionRank && <RankingPreview team={team} snapshot={divisionRank} divisionLevel={team.divisionLevel()}>
                                <Chip variant="outlined" icon={<TableChartOutlinedIcon />} sx={rankingPreviewChipSx} label={<Trans
                                    i18nKey="team_header.division_hatstats"
                                    values={{ division: team.divisionLevelName() }}
                                    components={{ rank: <RankingsLink
                                        leagueId={team.leagueId()}
                                        divisionLevel={team.divisionLevel()}
                                        ranking={hatstats}
                                        snapshot={divisionRank}
                                        text={rankText(divisionRank.position, rankings.divisionHatstatsPercent)}
                                    /> }}
                                />} />
                            </RankingPreview>}
                            {rankings.seriesHighlight && <Chip variant="outlined" label={t('team_header.series_best', {
                                position: numberFormat.format(rankings.seriesHighlight.position),
                                metrics: metricList.format(rankings.seriesHighlight.metrics.map(metric => t(`table.${metric}`))),
                                series: team.leagueUnitName(),
                            })} />}
                        </Stack>
                        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.5 }}>
                            {t('team_header.ranking_preview_hint')}
                        </Typography>
                    </Box>}
                    {header && <Stack direction="row" useFlexGap sx={{ flexWrap: 'wrap', gap: 1, alignItems: 'center' }}>
                        <Typography variant="body2" sx={{ fontWeight: 600 }}>{t('team_header.recent_form')}</Typography>
                        {header.recentForm.length ? header.recentForm.map(match => <FormResult
                            key={`${match.sourceSystem}-${match.matchId}`} match={match}
                        />) : <Typography variant="body2" color="text.secondary">{t('team_header.no_matches')}</Typography>}
                    </Stack>}
                    <Stack direction="row" useFlexGap sx={{ flexWrap: 'wrap', gap: 1 }}>
                        {header?.unbeatenStreak !== undefined && <Chip
                            size="small" label={t('team_header.unbeaten', { matches: numberFormat.format(header.unbeatenStreak) })}
                        />}
                        {header?.fanclubSize !== undefined && <Chip size="small" label={t('team_header.fanclub', {
                            size: numberFormat.format(header.fanclubSize),
                        })} />}
                        {rankings?.founding && <Chip size="small" label={<RankingsLink
                            leagueId={team.leagueId()}
                            ranking={RankingParametersProvider.FOUNDED_DATE()}
                            snapshot={{ ...rankings, position: rankings.founding.position }}
                            text={t('team_header.older_than', {
                                percent: numberFormat.format(rankings.founding.olderThanPercent),
                                country: team.leagueName(),
                            })}
                        />} />}
                    </Stack>
                </Stack>;
            }}
        />
    );

    return <Card as="section" className="shadow-sm">
        <Card.Header as="h2" className="lead mb-0">{team.teamName()}</Card.Header>
        <Box className="card-body" sx={{
            '& .blur': { position: 'static', height: 'auto', background: 'none', mb: 1 },
            '& .blur_loader': { position: 'static', transform: 'none' },
            '& .MuiChip-root .nav-link': { color: 'inherit' },
        }}>
            {content}
        </Box>
    </Card>;
}
