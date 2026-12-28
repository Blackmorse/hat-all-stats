import { Card } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import ExecutableComponent from '../../common/sections/HookExecutableComponent';
import { getClubBestMatches } from '../../rest/clients/TeamStatsClient';
import { toSingleMatch } from '../../rest/models/match/SingleMatch';
import type ClubBestMatch from '../../rest/models/team/ClubBestMatch';
import TeamMatchInfo from './TeamMatchInfo';

const categories = ['bestMatch', 'strongestOpponent', 'surprisingWin'] as const;

export default function ClubBestMatchesPage({ teamId, seasonOffset }: { teamId: number; seasonOffset: number }) {
    const { t, i18n } = useTranslation();
    const numberFormat = new Intl.NumberFormat(i18n.resolvedLanguage);

    return <Card className="mt-3 shadow" as="section" aria-labelledby="club-best-matches">
        <Card.Header as="h1" id="club-best-matches" className="lead mb-0">{t('club_best_matches.title')}</Card.Header>
        <Card.Body className="position-relative p-2 p-md-3" style={{ minHeight: 64 }}>
            <ExecutableComponent<number, ClubBestMatch[], ClubBestMatch[] | undefined>
                initialRequest={teamId}
                executeRequest={getClubBestMatches}
                responseToState={records => records}
                content={({ currentState: records }) => records ? <div className="d-grid gap-3">
                    {categories.map(category => {
                        const record = records.find(entry => entry.category === category);
                        return <Card as="article" key={category} className="shadow-sm">
                            <Card.Header className="bg-white d-flex flex-wrap align-items-center justify-content-between gap-2 py-3">
                                <h2 className="h5 mb-0">{t(`club_best_matches.${category}.title`)}</h2>
                                {record && <strong className="small">
                                    {t(`club_best_matches.${category}.value`, { value: numberFormat.format(record.value) })}
                                </strong>}
                            </Card.Header>
                            <Card.Body>
                                {record ? <TeamMatchInfo singleMatch={{ ...toSingleMatch(record.teamMatch), logos: record.logos }}
                                    stars={{ home: record.homeStars, away: record.awayStars }}
                                    context={{
                                        date: record.matchDate,
                                        season: record.teamMatch.season + seasonOffset,
                                        round: record.teamMatch.round,
                                        series: record.teamMatch.homeTeam,
                                        isCup: record.isCup,
                                    }} />
                                    : <p className="text-secondary small mb-0">{t('club_best_matches.empty')}</p>}
                            </Card.Body>
                        </Card>;
                    })}
                </div> : <></>}
            />
        </Card.Body>
    </Card>;
}
