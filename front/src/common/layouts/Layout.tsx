import { type JSX, useState, useEffect, Fragment, useId } from 'react'
import { YMInitializer } from 'react-yandex-metrika';
import { Container } from 'react-bootstrap'
import { AppBar, Box, Drawer, IconButton, useMediaQuery, useTheme } from '@mui/material'
import MenuIcon from '@mui/icons-material/Menu'
import CloseIcon from '@mui/icons-material/Close'
import { Link } from 'react-router-dom';
import CountryImage from '../elements/CountryImage';
import SupportHattid from '../widgets/SupportHattid';
import './Layout.css'
import {useTranslation} from 'react-i18next';
import Cookies from 'js-cookie';

interface Props {
    content: JSX.Element,
    leftMenu?: JSX.Element
    topMenu: JSX.Element
}

const Layout = (props: Props) => {
    const { t, i18n } = useTranslation()
    const theme = useTheme()
    const isDesktop = useMediaQuery(theme.breakpoints.up('md'))
    const [ desktopMenuOpen, setDesktopMenuOpen ] = useState(true)
    const [ mobileMenuOpen, setMobileMenuOpen ] = useState(false)
    const sideMenuId = useId()
    const sideMenuOpen = isDesktop ? desktopMenuOpen : mobileMenuOpen
    const sideMenuLabel = t('menu.sidebar')
    const direction = i18n.language === 'fa' ? 'rtl' : 'ltr'
    const closeMobileMenu = () => setMobileMenuOpen(false)

    useEffect(() => {
        if (isDesktop) setMobileMenuOpen(false)
    }, [isDesktop])

    useEffect(() => {
        if(Cookies.get('hattid_language')) {
            i18n.changeLanguage(Cookies.get('hattid_language') || 'en')
        }
    }, [i18n])

    function changeLanguage(lang: string) {
        Cookies.set('hattid_language', lang, { sameSite: "Lax", expires: 180})
        i18n.changeLanguage(lang)
    }

     const metrika = (import.meta.env.MODE !== undefined && import.meta.env.MODE === 'DEV') ? <></> : <YMInitializer accounts={[67069579]} /> 

    return <Fragment>
                 <header dir={direction}>
                    {metrika}
                    <Container fluid className='d-flex mb-1'>
                        <div className='me-auto ms-2'>
                            Follow me: 
                            <a className='ms-1' target='_tab' href='https://www.hattrick.org/goto.ashx?path=/MyHattrick/Inbox/?actionType=newMail%26userId=4040806'>
                                <img src='/hattrick_logo.png' alt='Hattrick' style={{height: '25px'}}/>
                            </a>
                            <a target='_tab' href='https://github.com/Blackmorse/hat-all-stats'>
                                <img src='/GitHub-logo.png' alt='GitHub' style={{height: '25px'}}/>
                            </a>
                            <a href='https://t.me/hattid_ht' target='_tab'>
                                <img src='/telegram_logo.png' alt='Telegram' style={{height: '25px'}}/>
                            </a>
                            <SupportHattid />
                        </div>

                        <div className='ms-auto me-2'>
                            <Link to='#' onClick={() => changeLanguage("en")} className='link'><CountryImage countryId={2} text='en'/></Link>
                            <Link to='#' onClick={() => changeLanguage("es")} className='link'><CountryImage countryId={36} text='es'/></Link>
                            <Link to='#' onClick={() => changeLanguage("de")} className='link'><CountryImage countryId={3} text='de'/></Link>
                            <Link to='#' onClick={() => changeLanguage("hr")} className='link'><CountryImage countryId={58} text='hr'/></Link>
                            <Link to='#' onClick={() => changeLanguage("it")} className='link'><CountryImage countryId={4} text='it'/></Link>
                            <Link to='#' onClick={() => changeLanguage("ru")} className='link'><CountryImage countryId={35} text='ru'/></Link>
                            <Link to='#' onClick={() => changeLanguage("tr")} className='link'><CountryImage countryId={32} text='tr'/></Link>
                            <Link to='#' onClick={() => changeLanguage("fa")} className='link'><CountryImage countryId={85} text='fa'/></Link>
                        </div>
                    </Container>
                    <AppBar position="static" sx={{ backgroundColor: '#0a720a' }}>
                        <Box sx={{ display: 'flex', alignItems: 'center', px: 1 }}>
                            {props.leftMenu && <IconButton
                                color="inherit"
                                size="large"
                                aria-label={sideMenuLabel}
                                aria-expanded={sideMenuOpen}
                                aria-controls={sideMenuId}
                                aria-haspopup={isDesktop ? undefined : 'dialog'}
                                onClick={() => isDesktop
                                    ? setDesktopMenuOpen(open => !open)
                                    : setMobileMenuOpen(open => !open)}
                            >
                                <MenuIcon />
                            </IconButton>}
                            <Box sx={{ flex: 1, minWidth: 0 }}>{props.topMenu}</Box>
                        </Box>
                    </AppBar>
                </header>
                <Box dir={direction} sx={{
                    display: 'grid',
                    gridTemplateColumns: props.leftMenu && isDesktop && desktopMenuOpen
                        ? { md: 'minmax(0, 1fr) minmax(0, 2fr)', lg: 'minmax(0, 1fr) minmax(0, 3fr)' }
                        : 'minmax(0, 1fr)',
                    gap: 3,
                    px: 1.5,
                }}>
                    {props.leftMenu && (isDesktop
                        ? <Box
                            component="nav"
                            id={sideMenuId}
                            aria-label={sideMenuLabel}
                            sx={{ display: desktopMenuOpen ? undefined : 'none', mt: 2 }}
                        >
                            {props.leftMenu}
                        </Box>
                        : <Drawer
                            anchor={direction === 'rtl' ? 'right' : 'left'}
                            open={mobileMenuOpen}
                            onClose={closeMobileMenu}
                            ModalProps={{ keepMounted: true }}
                            slotProps={{
                                paper: {
                                    dir: direction,
                                    id: sideMenuId,
                                    'aria-label': sideMenuLabel,
                                    sx: { width: 320, maxWidth: '85vw', px: 2 },
                                },
                            }}
                        >
                            <Box sx={{ display: 'flex', justifyContent: 'flex-end' }}>
                                <IconButton size="large" aria-label={t('menu.close_sidebar')} onClick={closeMobileMenu}>
                                    <CloseIcon />
                                </IconButton>
                            </Box>
                            <Box component="nav" onClick={event => {
                                if (event.target instanceof Element && event.target.closest('a[href]') &&
                                    !event.ctrlKey && !event.metaKey && !event.shiftKey && !event.altKey) {
                                    closeMobileMenu()
                                }
                            }}>
                                {props.leftMenu}
                            </Box>
                        </Drawer>
                    )}
                    <Box>{props.content}</Box>
                </Box>
                 <footer className='container-fluid small-font text-muted d-flex'>
                    <span className='ms-auto me-2'>Powered by React, Scala Play & ClickHouse. <a className="aside_link" target="_tab" href="https://github.com/Blackmorse/hat-all-stats">GitHub</a></span>
                 </footer>  
        </Fragment>
}
 export default Layout
