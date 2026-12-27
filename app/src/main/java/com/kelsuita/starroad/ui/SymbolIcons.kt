package com.kelsuita.starroad.ui

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.BankCard
import top.yukonga.miuix.kmp.icon.symbol.BankCards
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.CreditSelection
import top.yukonga.miuix.kmp.icon.symbol.Currency
import top.yukonga.miuix.kmp.icon.symbol.Date
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.DrawerListHandle
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.MoreSettings
import top.yukonga.miuix.kmp.icon.symbol.MoveFile
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.PrivacySecurity
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.icon.symbol.Replace
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.SharedMembers
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.SystemUpdate
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Wallet
import top.yukonga.miuix.kmp.symbol.toImageVector

// Cached variable symbols materialized once so recompositions do not rebuild vector paths.
internal val iconAdd: ImageVector by lazy { MiuixIcons.Symbol.Add.toImageVector() }
internal val iconBack: ImageVector by lazy { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
internal val iconChevronForward: ImageVector by lazy { MiuixIcons.Symbol.ChevronForward.toImageVector() }
internal val iconClose: ImageVector by lazy { MiuixIcons.Symbol.Close1.toImageVector() }
internal val iconHome: ImageVector by lazy { MiuixIcons.Symbol.HomeScreen.toImageVector() }
internal val iconAccounts: ImageVector by lazy { MiuixIcons.Symbol.BankCards.toImageVector() }
internal val iconBankCard: ImageVector by lazy { MiuixIcons.Symbol.BankCard.toImageVector() }
internal val iconWallet: ImageVector by lazy { MiuixIcons.Symbol.Wallet.toImageVector() }
internal val iconChart: ImageVector by lazy { MiuixIcons.Symbol.DigitalStatistics.toImageVector() }
internal val iconMore: ImageVector by lazy { MiuixIcons.Symbol.More.toImageVector() }
internal val iconMoreSettings: ImageVector by lazy { MiuixIcons.Symbol.MoreSettings.toImageVector() }
internal val iconSettings: ImageVector by lazy { MiuixIcons.Symbol.Settings.toImageVector() }
internal val iconAppSettings: ImageVector by lazy { MiuixIcons.Symbol.AppSettings.toImageVector() }
internal val iconShow: ImageVector by lazy { MiuixIcons.Symbol.Show.toImageVector() }
internal val iconHide: ImageVector by lazy { MiuixIcons.Symbol.Hide.toImageVector() }
internal val iconSearch: ImageVector by lazy { MiuixIcons.Symbol.Search.toImageVector() }
internal val iconRefresh: ImageVector by lazy { MiuixIcons.Symbol.Refresh.toImageVector() }
internal val iconImport: ImageVector by lazy { MiuixIcons.Symbol.Import.toImageVector() }
internal val iconBackup: ImageVector by lazy { MiuixIcons.Symbol.Backup.toImageVector() }
internal val iconBackupData: ImageVector by lazy { MiuixIcons.Symbol.BackupData.toImageVector() }
internal val iconCloud: ImageVector by lazy { MiuixIcons.Symbol.CloudFill.toImageVector() }
internal val iconDelete: ImageVector by lazy { MiuixIcons.Symbol.Delete.toImageVector() }
internal val iconBook: ImageVector by lazy { MiuixIcons.Symbol.Book.toImageVector() }
internal val iconTheme: ImageVector by lazy { MiuixIcons.Symbol.SystemPersonalization.toImageVector() }
internal val iconAccounting: ImageVector by lazy { MiuixIcons.Symbol.CreditSelection.toImageVector() }
internal val iconNotifications: ImageVector by lazy { MiuixIcons.Symbol.Notifications.toImageVector() }
internal val iconSecurity: ImageVector by lazy { MiuixIcons.Symbol.PrivacySecurity.toImageVector() }
internal val iconExtension: ImageVector by lazy { MiuixIcons.Symbol.Tune.toImageVector() }
internal val iconAbout: ImageVector by lazy { MiuixIcons.Symbol.Info.toImageVector() }
internal val iconStore: ImageVector by lazy { MiuixIcons.Symbol.Store.toImageVector() }
internal val iconTags: ImageVector by lazy { MiuixIcons.Symbol.Tags.toImageVector() }
internal val iconMembers: ImageVector by lazy { MiuixIcons.Symbol.SharedMembers.toImageVector() }
internal val iconDate: ImageVector by lazy { MiuixIcons.Symbol.Date.toImageVector() }
internal val iconLocation: ImageVector by lazy { MiuixIcons.Symbol.Location.toImageVector() }
internal val iconFilter: ImageVector by lazy { MiuixIcons.Symbol.Filter.toImageVector() }
internal val iconListView: ImageVector by lazy { MiuixIcons.Symbol.ListView.toImageVector() }
internal val iconGridView: ImageVector by lazy { MiuixIcons.Symbol.GridView.toImageVector() }
internal val iconSelectAll: ImageVector by lazy { MiuixIcons.Symbol.SelectAll.toImageVector() }
internal val iconMoveBook: ImageVector by lazy { MiuixIcons.Symbol.MoveFile.toImageVector() }
internal val iconCurrency: ImageVector by lazy { MiuixIcons.Symbol.Currency.toImageVector() }
internal val iconNotes: ImageVector by lazy { MiuixIcons.Symbol.Notes.toImageVector() }
internal val iconOk: ImageVector by lazy { MiuixIcons.Symbol.Ok.toImageVector() }
internal val iconEdit: ImageVector by lazy { MiuixIcons.Symbol.Edit.toImageVector() }
internal val iconSort: ImageVector by lazy { MiuixIcons.Symbol.Sort1.toImageVector() }
internal val iconDragHandle: ImageVector by lazy { MiuixIcons.Symbol.DrawerListHandle.toImageVector() }
internal val iconSystemUpdate: ImageVector by lazy { MiuixIcons.Symbol.SystemUpdate.toImageVector() }
internal val iconLink: ImageVector by lazy { MiuixIcons.Symbol.Link.toImageVector() }
internal val iconCycle: ImageVector by lazy { MiuixIcons.Symbol.Replace.toImageVector() }
internal val iconImage: ImageVector by lazy { MiuixIcons.Symbol.Image.toImageVector() }
internal val iconCopy: ImageVector by lazy { MiuixIcons.Symbol.Copy.toImageVector() }
internal val iconRename: ImageVector by lazy { MiuixIcons.Symbol.Rename.toImageVector() }
