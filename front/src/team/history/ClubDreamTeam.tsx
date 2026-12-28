import { useState } from 'react';
import { Form } from 'react-bootstrap';
import { useTranslation } from 'react-i18next';
import DreamTeamLineup from '../../common/pages/dreamteam/DreamTeamLineup';
import ExecutableComponent from '../../common/sections/HookExecutableComponent';
import { getClubDreamTeam } from '../../rest/clients/TeamStatsClient';
import type ClubDreamTeamCandidate from '../../rest/models/team/ClubDreamTeamCandidate';
import type { ClubDreamTeamCategory } from '../../rest/models/team/ClubDreamTeamCandidate';

const categories: ClubDreamTeamCategory[] = ['performers', 'goalMachines', 'legends'];

export default function ClubDreamTeam({ teamId }: { teamId: number }) {
    const { t, i18n } = useTranslation();
    const [category, setCategory] = useState<ClubDreamTeamCategory>('performers');
    const countKey = category === 'legends' ? 'hall_of_fame.legend.value' : 'hall_of_fame.goalMachine.value';
    const numberFormat = new Intl.NumberFormat(i18n.resolvedLanguage);

    return <section className="mt-4 border-top pt-3" aria-labelledby="club-dream-team">
        <h2 id="club-dream-team" className="h4 mb-1">{t('club_dream_team.title')}</h2>
        <p className="text-secondary mb-3">{t('club_dream_team.description')}</p>
        <div className="position-relative" style={{ minHeight: 80 }}>
            <ExecutableComponent<number, ClubDreamTeamCandidate[], ClubDreamTeamCandidate[] | undefined>
                initialRequest={teamId}
                executeRequest={getClubDreamTeam}
                responseToState={candidates => candidates}
                content={({ currentState: candidates }) => {
                    if (!candidates) return <></>;
                    if (!candidates.length) return <p className="mb-0">{t('hall_of_fame.empty')}</p>;
                    const players = candidates.filter(candidate => candidate.category === category)
                        .map(({ player, value, avatar }) => ({ ...player, value, avatar }));

                    return <DreamTeamLineup
                        players={players}
                        hideClubInfo
                        uniquePlayers
                        playerStat={category === 'performers' ? undefined
                            : player => t(countKey, { value: numberFormat.format(player.value) })}
                        controls={<Form.Select size="sm" className="w-auto" aria-label={t('club_dream_team.ranking')}
                            value={category} onChange={event => setCategory(event.target.value as ClubDreamTeamCategory)}>
                            {categories.map(option =>
                                <option key={option} value={option}>{t(`club_dream_team.${option}`)}</option>
                            )}
                        </Form.Select>}
                    />;
                }}
            />
        </div>
    </section>;
}
