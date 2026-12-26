import './About.css'
import { Link } from 'react-router-dom';
import { Card } from 'react-bootstrap';
import { Trans, useTranslation } from 'react-i18next';
import SupportHattidContent from '../common/widgets/SupportHattidContent';

const HATTRICK_MAIL_URL = 'https://www.hattrick.org/goto.ashx?path=/MyHattrick/Inbox/?actionType=newMail%26userId=4040806'
const CHPP_RATING_URL = 'https://www.hattrick.org/goto.ashx?path=/Community/CHPP/ChppProgramDetails.aspx?ApplicationId=5044'

const featureKeys = [
    'about.feature_teams',
    'about.feature_players',
    'about.feature_matches',
    'about.feature_team_tools'
]

const AboutSection = () => {
    const { t } = useTranslation()

    return <Card className="mt-3 shadow">
        <Card.Header className="lead">{t('about.title')}</Card.Header>
        <Card.Body>
            <article className="about_section">
                <p>
                    <Trans i18nKey='about.intro'
                        components={{ hattrick: <a href="https://hattrick.org" target="_tab" /> }} />
                </p>
                <p>{t('about.history')}</p>
                <p>{t('about.levels')}</p>
                <p className='mb-1'>{t('about.features_title')}</p>
                <ul>
                    {featureKeys.map(key => <li key={key}>{t(key)}</li>)}
                </ul>
                <p>{t('about.updates')}</p>
                <p>
                    <Trans i18nKey='about.start'
                        components={{ overview: <Link to="/worldOverview" /> }} />
                </p>
                <p>
                    <Trans i18nKey='about.contact'
                        components={{
                            hattrick: <a href={HATTRICK_MAIL_URL} target="_tab" />,
                            telegram: <a href="https://t.me/hattid_ht" target="_tab" />,
                            github: <a href="https://github.com/Blackmorse/hat-all-stats" target="_tab" />
                        }} />
                </p>

                <h5 className='mt-4'>{t('donations.title')}</h5>
                <div className='about_support'>
                    <SupportHattidContent />
                </div>
                <p className='mt-3'>
                    <Trans i18nKey='about.rate'
                        components={{ rate: <a href={CHPP_RATING_URL} target="_tab" /> }} />
                </p>
            </article>
        </Card.Body>
    </Card>
}

export default AboutSection
