package app.lekto.text

/**
 * French, the second language the app ships (ADR-0034): a complete table of the
 * app's own texts, defined against the English base, so choosing French in
 * **Settings → App language** re-renders the whole interface with no relaunch.
 */
internal val FrenchTexts: AppTexts by lazy { AppTexts(FrenchTable, FrenchLanguageNames, EnglishTable) }

/** The one French word for "try again", shared by the catalogue, settings and guide actions. */
private const val TRY_AGAIN_TEXT: String = "Réessayer"

private val FrenchTable: Map<TextKey, String> = mapOf(
    // Navigation and controls.
    TextKey.LIBRARY to "Bibliothèque",
    TextKey.CATALOGUE to "Catalogue",
    TextKey.SETTINGS to "Réglages",
    TextKey.VOCABULARY to "Vocabulaire",
    TextKey.LANGUAGES to "Langues",
    TextKey.ATTRIBUTION to "Attribution",
    TextKey.BACK to "Retour",
    TextKey.DISMISS to "Fermer",
    TextKey.DELETE to "Supprimer",
    TextKey.CANCEL to "Annuler",
    TextKey.CLOSE to "Fermer",
    TextKey.SHOW to "Afficher",
    TextKey.HIDE to "Masquer",
    TextKey.SEARCH to "Rechercher",
    TextKey.CLEAR_SEARCH to "Effacer la recherche",

    // Platform file dialogs.
    TextKey.PICK_BOOK_TITLE to "Importer un livre",
    TextKey.EXPORT_VAULT_TITLE to "Exporter le coffre",
    TextKey.IMPORT_VAULT_TITLE to "Importer un coffre",

    // Library.
    TextKey.LIBRARY_EMPTY_TITLE to "Aucun livre pour l'instant",
    TextKey.LIBRARY_EMPTY to "Un EPUB ou un fichier texte, et le premier mot est à une minute.",
    TextKey.IMPORT_BOOK to "Importer un livre",
    TextKey.LIBRARY_FIRST_RUN to "Commencez par l'échantillon ci-dessous, ou importez votre propre livre.",
    TextKey.SAMPLE_MARK to "Échantillon",
    TextKey.SAMPLE_DELETE_TITLE to "Retirer l'échantillon ?",
    TextKey.SAMPLE_DELETE_MESSAGE to
        "Lekto supprimera les fichiers de l'échantillon. Vos propres livres et mots restent.",
    TextKey.REMOVE to "Retirer",
    TextKey.LIBRARY_SAMPLE_FAILED to "L'échantillon n'a pas pu être écrit.",
    TextKey.LIBRARY_SAMPLE_REMOVE_FAILED to "L'échantillon n'a pas pu être retiré.",
    TextKey.LIBRARY_LOADING to "Chargement de vos livres",
    TextKey.READING_STATE_UNREAD to "À lire",
    TextKey.READING_STATE_IN_PROGRESS to "En cours",
    TextKey.READING_STATE_FINISHED to "Terminé",
    TextKey.LIBRARY_ALL_FINISHED to "Tous vos livres sont terminés.",
    TextKey.LIBRARY_NO_BOOKS_IN_STATE to "Aucun livre dans cet état.",
    TextKey.SHOW_ALL_BOOKS to "Afficher tous les livres",
    TextKey.LIBRARY_BLOCK_PROGRESS to "{0} %",
    TextKey.LIBRARY_BLOCK_PROGRESS_AFTER_CHAPTER to "· {0} %",
    TextKey.LIBRARY_BLOCK_MEASURING to "…",
    TextKey.LIBRARY_BLOCK_MEASURING_AFTER_CHAPTER to "· …",
    TextKey.RESUME to "Reprendre",
    TextKey.OTHER_BOOKS to "Autres livres",
    TextKey.IMPORT to "Importer",
    TextKey.IMPORTING to "Importation…",
    TextKey.IMPORT_PROGRESS to "Progression de l'importation",
    TextKey.DELETE_BOOK_TITLE to "Supprimer « {0} » ?",
    TextKey.DELETE_BOOK_MESSAGE to "Lekto supprimera « {0} ». Cette action est irréversible.",
    TextKey.ERROR_DETAIL to "Erreur : {0}",
    TextKey.NO_BOOKS_MATCH_QUERY to "Aucun livre ne correspond à « {0} ».",
    TextKey.LIBRARY_ROW_PROGRESS to "{0} %",
    TextKey.LIBRARY_ROW_PROGRESS_WITH_AUTHOR to "{0} · {1} %",
    TextKey.LIBRARY_ROW_NOT_STARTED to "Non commencé",
    TextKey.LIBRARY_ROW_NOT_STARTED_WITH_AUTHOR to "{0} · Non commencé",
    TextKey.LIBRARY_ROW_MEASURING to "…",
    TextKey.LIBRARY_ROW_MEASURING_WITH_AUTHOR to "{0} · …",
    TextKey.LIBRARY_ROW_MEASURING_DESCRIPTION to "La progression de lecture est en cours de calcul.",
    TextKey.LIBRARY_ROW_FINISHED to "Terminé",
    TextKey.LIBRARY_ROW_FINISHED_WITH_AUTHOR to "{0} · Terminé",

    // Catalogue.
    TextKey.CATALOGUE_COUNT_ONE to "1 livre",
    TextKey.CATALOGUE_COUNT_MANY to "{0} livres",
    TextKey.CATALOGUE_STATE_NOT_DOWNLOADED to "Non téléchargé",
    TextKey.CATALOGUE_STATE_DOWNLOADING to "Téléchargement",
    TextKey.CATALOGUE_STATE_FAILED to "Échec",
    TextKey.CATALOGUE_STATE_IN_LIBRARY to "Dans votre bibliothèque",
    TextKey.CATALOGUE_ROW_META to "{0} · {1}",
    TextKey.CATALOGUE_ROW_DESCRIPTION to "{0}. {1}. {2}. {3}.",
    TextKey.CATALOGUE_ROW_DESCRIPTION_NO_AUTHOR to "{0}. {1}. {2}.",
    TextKey.CATALOGUE_OPEN to "Ouvrir",
    TextKey.CATALOGUE_LANGUAGE_FILTER to "Filtrer par langue",
    TextKey.CATALOGUE_PERCENT to "{0} %",
    TextKey.CATALOGUE_READ to "Lire",
    TextKey.CATALOGUE_BACK_TO_CATALOGUE to "Retour au catalogue",
    TextKey.CATALOGUE_DOWNLOAD_FAILED to "Le téléchargement a échoué. Vérifiez la connexion et réessayez.",
    TextKey.RETRY to TRY_AGAIN_TEXT,
    TextKey.CATALOGUE_CREDIT_AUTHOR to "Texte de {0}.",
    TextKey.CATALOGUE_CREDIT_PUBLIC_DOMAIN to "Édition du domaine public de {0}, sous {1}.",
    TextKey.CATALOGUE_CREDIT_LICENSED to "Édition de {0}, sous {1}.",
    TextKey.CATALOGUE_DOWNLOAD_PROGRESS to "Progression du téléchargement de {0}",
    TextKey.CATALOGUE_SOURCE_PAGE to "Ouvrir la page source",

    // Vocabulary.
    TextKey.VOCABULARY_EMPTY_TITLE to "Aucun mot enregistré",
    TextKey.VOCABULARY_EMPTY to "Touchez un mot pendant la lecture, et il apparaîtra ici.",
    TextKey.VOCABULARY_COUNT_ONE to "1 mot",
    TextKey.VOCABULARY_COUNT_MANY to "{0} mots",
    TextKey.ALL_LEVELS to "Tous les niveaux",
    TextKey.MASTERY_UNKNOWN to "Inconnu",
    TextKey.MASTERY_RECOGNIZED to "Reconnu",
    TextKey.MASTERY_FAMILIAR to "Familier",
    TextKey.MASTERY_LEARNED to "Appris",
    TextKey.MASTERY_KNOWN to "Maîtrisé",
    TextKey.NO_WORDS_TO_SHOW to "Aucun mot à afficher.",
    TextKey.NO_WORDS_MATCH_QUERY to "Aucun mot ne correspond à « {0} ».",
    TextKey.NO_WORDS_MATCH_QUERY_AT_LEVEL to "Aucun mot ne correspond à « {0} » au niveau {1}.",
    TextKey.NO_WORDS_AT_LEVEL to "Aucun mot au niveau {0}.",
    TextKey.NO_WORDS_MATCH_DETAIL to "La recherche porte sur le mot, sa traduction et sa phrase.",
    TextKey.DELETE_WORD_TITLE to "Supprimer « {0} » ?",
    TextKey.DELETE_WORD_MESSAGE to
        "L'entrée sera retirée de votre vocabulaire. " +
        "Le mot pourra être enregistré de nouveau en le touchant dans le livre.",
    TextKey.CHANGE_LEVEL to "Changer le niveau",
    TextKey.VOCABULARY_LEVEL_HINT to "Choisissez un mot pour changer son niveau.",

    // Reader.
    TextKey.PREVIOUS_PAGE to "Page précédente",
    TextKey.NEXT_PAGE to "Page suivante",
    TextKey.READING_PROGRESS to "{0} %",
    TextKey.END_OF_BOOK to "FIN",
    TextKey.MARK_AS_FINISHED to "Marquer comme terminé",
    TextKey.MARK_AS_UNFINISHED to "Marquer comme non terminé",
    TextKey.BACK_TO_LIBRARY to "Retour à la bibliothèque",
    TextKey.CHAPTERS to "Chapitres",
    TextKey.NO_CHAPTERS to "Ce livre n'a pas de liste de chapitres.",
    TextKey.READER_OPEN_FAILED to "Impossible d'ouvrir ce livre.",
    TextKey.READING_PREFERENCES to "Aa",
    TextKey.READING_TEXT to "Texte",
    TextKey.READING_FACE to "Police du texte",
    TextKey.READING_FACE_SERIF to "À empattements",
    TextKey.READING_FACE_SANS_SERIF to "Sans empattements",
    TextKey.READING_SIZE to "Taille du texte",
    TextKey.READING_SMALLER to "Réduire",
    TextKey.READING_LARGER to "Agrandir",
    TextKey.READING_MARGINS to "Marges",
    TextKey.READING_MARGIN_NARROW to "Étroites",
    TextKey.READING_MARGIN_COMFORTABLE to "Confortables",
    TextKey.READING_MARGIN_WIDE to "Larges",

    // Word lookup panel.
    TextKey.LISTEN to "Écouter",
    TextKey.MASTERY to "Maîtrise",
    TextKey.NOT_IN_DICTIONARY to "« {0} » n'est pas dans le dictionnaire hors ligne.",
    TextKey.NO_VOICE_FOR_LANGUAGE to "Aucune voix n'est installée pour « {0} ».",
    TextKey.NO_VOICE_FOR_UNKNOWN_LANGUAGE to "Aucune voix n'est installée pour cette langue.",
    TextKey.TRANSLATE_ONLINE to "Traduire en ligne",

    // Phrase lookup panel.
    TextKey.QUOTED_PHRASE to "« {0} »",
    TextKey.NO_ENGINE_PROMPT to
        "Une phrase a besoin d'un traducteur. Un mot se consulte dans votre dictionnaire hors ligne.",
    TextKey.TRANSLATING to "Traduction…",
    TextKey.PROVIDER_RETURNED_NO_TRANSLATION to "Le fournisseur n'a renvoyé aucune traduction.",
    TextKey.OFFLINE_RETURNED_NO_TRANSLATION to "Le traducteur hors ligne n'a renvoyé aucune traduction.",
    TextKey.NO_TRANSLATION_SERVICE to "Aucun service de traduction n'est disponible pour cette phrase.",
    TextKey.LOADING_MODEL to "Chargement du modèle…",
    TextKey.USE_PROVIDER to "Utiliser votre fournisseur",
    TextKey.WHY_THE_WHOLE_SENTENCE to "Pourquoi la phrase entière ?",
    TextKey.WHOLE_SENTENCE_EXPLANATION to
        "Le traducteur hors ligne traduit toute la phrase, car le sens d'un mot dépend de son contexte. " +
        "La partie sélectionnée est en gras.",
    TextKey.TRANSLATION_STOPPED to "Traduction arrêtée.",
    TextKey.OFFLINE_NOT_INSTALLED to "Le traducteur hors ligne n'est pas installé.",
    TextKey.OFFLINE_BELOW_FLOOR to "Le traducteur hors ligne nécessite un téléphone avec 6 Go de mémoire.",
    TextKey.OFFLINE_LOAD_FAILED to "Le traducteur hors ligne n'a pas démarré.",
    TextKey.OFFLINE_OUT_OF_MEMORY to "Le traducteur hors ligne a manqué de mémoire.",
    TextKey.OFFLINE_MODEL_DAMAGED to "Le fichier du modèle est endommagé.",
    TextKey.OFFLINE_MODEL_DOWNLOADING to "Téléchargement du modèle…",
    TextKey.OFFLINE_UNAVAILABLE to "Le traducteur hors ligne n'est pas disponible dans cette version.",

    // Settings.
    TextKey.SECTION_APPEARANCE to "Apparence",
    TextKey.SECTION_APP_LANGUAGE to "Langue de l'application",
    TextKey.SECTION_LANGUAGES to "Langues",
    TextKey.SECTION_SYNC to "Synchronisation",
    TextKey.SECTION_LLM_PROVIDER to "Fournisseur LLM",
    TextKey.SECTION_TRANSLATION to "Traduction",
    TextKey.SECTION_TRANSLATION_MODEL to "Modèle hors ligne",
    TextKey.TRANSLATION_ENGINE_GROUP to "Moteur",
    TextKey.TRANSLATION_CONFIGURATION_GROUP to "Configuration",
    TextKey.TRANSLATION_UNAVAILABLE to "La traduction hors ligne n'est pas disponible dans cette version.",
    TextKey.OFFLINE_TRANSLATOR to "Traducteur hors ligne",
    TextKey.YOUR_PROVIDER to "Votre fournisseur",
    TextKey.TRANSLATION_INDEX_OFFLINE to "Traducteur hors ligne",
    TextKey.TRANSLATION_INDEX_BELOW_FLOOR to "Indisponible sur ce téléphone",
    TextKey.TRANSLATION_INDEX_CONFIGURE to "À configurer",
    TextKey.TRANSLATION_PROVIDER_NOT_CONFIGURED to "Configurer un fournisseur",
    TextKey.TRANSLATION_CONFIGURE_PROVIDER to "Configurer le fournisseur",
    TextKey.TRANSLATION_MODEL_STATUS_DOWNLOADING to "Téléchargement…",
    TextKey.TRANSLATION_MODEL_STATUS_CHECKING to "Vérification…",
    TextKey.TRANSLATION_MODEL_STATUS_FAILED to "Échec",
    TextKey.TRANSLATION_MODEL_STATUS_NO_SPACE to "Espace insuffisant",
    TextKey.TRANSLATION_MODEL_STATUS_UPDATE to "Mise à jour disponible",
    TextKey.MODEL_NOT_DOWNLOADED to "Non téléchargé",
    TextKey.MODEL_DOWNLOADING_PERCENT to "Téléchargement · {0} %",
    TextKey.MODEL_DOWNLOAD_PROGRESS_DETAIL to "{0} sur {1}",
    TextKey.MODEL_CHECKING to "Vérification du fichier…",
    TextKey.MODEL_INSTALLED to "Installé",
    TextKey.MODEL_UPDATE_AVAILABLE to "Une nouvelle version est disponible.",
    TextKey.MODEL_DOWNLOAD_FAILED to "Échec du téléchargement.",
    TextKey.MODEL_DOWNLOAD_FAILED_DETAIL to
        "Le téléchargement a été interrompu ou endommagé. Réessayez.",
    TextKey.MODEL_NO_SPACE to "Espace insuffisant.",
    TextKey.MODEL_NO_SPACE_DETAIL to "Il faut {0}. {1} libres.",
    TextKey.MODEL_BELOW_FLOOR to "Indisponible sur ce téléphone.",
    TextKey.MODEL_BELOW_FLOOR_DETAIL to "Il faut un téléphone avec 6 Go de mémoire.",
    TextKey.MODEL_LANGUAGES to "{0} langues",
    TextKey.MODEL_DELETE_TITLE to "Supprimer le traducteur hors ligne ?",
    TextKey.MODEL_DELETE_MESSAGE_PROVIDER to
        "Votre fournisseur répondra jusqu'à ce que vous le téléchargiez à nouveau.",
    TextKey.MODEL_DELETE_MESSAGE_NO_PROVIDER to
        "Téléchargez-le à nouveau quand vous voudrez traduire hors ligne.",
    TextKey.TRY_AGAIN to TRY_AGAIN_TEXT,
    TextKey.SETTINGS_GROUP_READING to "Lecture",
    TextKey.SETTINGS_GROUP_DATA to "Données",
    TextKey.SETTINGS_GROUP_APPLICATION to "Application",
    TextKey.SETTINGS_READING_LANGUAGES to "Langues de lecture",
    TextKey.SETTINGS_NO_READING_LANGUAGES to "Aucune pour l'instant",
    TextKey.SETTINGS_NOT_AVAILABLE to "Indisponible",
    TextKey.PROVIDER_CONFIGURED to "{0}, configuré",
    TextKey.ABOUT to "À propos",
    TextKey.ABOUT_VERSION to "Version {0}",
    TextKey.ABOUT_LICENCE to
        "Lekto est un logiciel libre, publié sous la licence GNU Affero General Public License v3.0.",
    TextKey.ABOUT_SOURCE to "Code source",
    TextKey.VAULT_AND_SYNC to "Coffre et synchronisation",
    TextKey.LANGUAGES_SECTION_DESCRIPTION to
        "La difficulté des mots colore chaque mot selon sa difficulté pour votre niveau, et le " +
        "dictionnaire hors ligne cherche les mots sans réseau. Définissez votre niveau pour une " +
        "langue, puis téléchargez ce qui lui manque.",
    TextKey.LANGUAGES_BY_LANGUAGE to "Par langue",
    TextKey.VAULT_SECTION_DESCRIPTION to
        "Le coffre vit dans le stockage privé de l'application. Il contient vos livres, votre " +
        "vocabulaire et vos positions de lecture.",
    TextKey.VAULT_UNAVAILABLE to "L'export et l'import du coffre ne sont pas disponibles dans cette version.",
    TextKey.EXPORT_VAULT to "Exporter le coffre",
    TextKey.IMPORT_VAULT to "Importer un coffre",
    TextKey.PROVIDER_SECTION_DESCRIPTION to
        "Une phrase sélectionnée peut être traduite par votre fournisseur. La clé reste dans le " +
        "trousseau de cet appareil ; vos livres ne quittent jamais le coffre.",
    TextKey.PROVIDER_UNAVAILABLE to
        "La connexion à un fournisseur LLM n'est pas disponible dans cette version.",
    TextKey.PROVIDER to "Fournisseur",
    TextKey.BASE_URL to "URL de base",
    TextKey.API_KEY to "Clé API",
    TextKey.MODEL to "Modèle",
    TextKey.CHOOSE_A_PROVIDER to "Choisir un fournisseur",
    TextKey.KEY_STORED to "Une clé est enregistrée.",
    TextKey.REMOVE_KEY to "Supprimer la clé",
    TextKey.CONNECTION to "Connexion",
    TextKey.APP_LANGUAGE_DESCRIPTION to "La langue que Lekto utilise pour ses propres textes.",
    TextKey.THEME_SYSTEM to "Système",
    TextKey.THEME_SYSTEM_DESCRIPTION to "Suit le réglage de l'appareil.",
    TextKey.THEME_LIGHT to "Clair",
    TextKey.THEME_LIGHT_DESCRIPTION to "Papier chaud, encre noire.",
    TextKey.THEME_DARK to "Sombre",
    TextKey.THEME_DARK_DESCRIPTION to "Nuit chaude, encre claire.",
    TextKey.THEME_SEPIA to "Sépia",
    TextKey.THEME_SEPIA_DESCRIPTION to "Papier chiffon.",

    // Sync.
    TextKey.SYNC_FOLDER_WARNING to
        "Syncthing, Dropbox, iCloud Drive et similaires ajouteraient un second écrivain sur les mêmes " +
        "fichiers et pourraient les corrompre. Utilisez la synchronisation propre à Lekto.",
    TextKey.SYNC_FOLDER_WARNING_TITLE to
        "Ne pointez pas un outil de synchronisation de dossiers vers votre coffre",
    TextKey.SYNC_UNAVAILABLE to "La synchronisation n'est pas disponible dans cette version.",
    TextKey.SERVER_ADDRESS to "Adresse du serveur",
    TextKey.USERNAME to "Nom d'utilisateur",
    TextKey.APPLICATION_PASSWORD to "Mot de passe d'application",
    TextKey.SYNC_NOW to "Synchroniser maintenant",
    TextKey.DISCONNECT to "Déconnecter",
    TextKey.SYNC_LAST_JUST_NOW to "Synchronisé à l'instant.",
    TextKey.SYNC_LAST_MINUTE to "Synchronisé il y a 1 minute.",
    TextKey.SYNC_LAST_MINUTES to "Synchronisé il y a {0} minutes.",
    TextKey.SYNC_LAST_HOUR to "Synchronisé il y a 1 heure.",
    TextKey.SYNC_LAST_HOURS to "Synchronisé il y a {0} heures.",
    TextKey.SYNC_LAST_DAY to "Synchronisé il y a 1 jour.",
    TextKey.SYNC_LAST_DAYS to "Synchronisé il y a {0} jours.",
    TextKey.SYNC_STATUS_ON to "La synchronisation est active.",
    TextKey.SYNC_STATUS_OFF to "La synchronisation est inactive.",
    TextKey.SYNC_STATUS_NOT_SET_UP to "La synchronisation n'est pas encore configurée.",

    // Languages surface.
    TextKey.RELOAD_LIST to "Recharger la liste",
    TextKey.TRANSLATION_LANGUAGE to "Langue de traduction",
    TextKey.NOT_SET to "Non défini",
    TextKey.LANGUAGES_EMPTY_AVAILABLE to "Lekto ne propose encore aucune langue pour la lecture.",
    TextKey.LANGUAGES_EMPTY_UNAVAILABLE to
        "Lekto n'a pas encore chargé la liste des langues qu'il propose. Rechargez la liste ou vérifiez " +
        "votre connexion.",
    TextKey.LOADING_LANGUAGES to "Chargement de la liste des langues…",
    TextKey.LANGUAGES_LIST_NOT_LOADED to "Liste non chargée.",
    TextKey.DIFFICULTY_NOT_PUBLISHED to
        "Lekto ne publie pas encore de données de difficulté des mots pour cette langue.",
    TextKey.DOWNLOAD to "Télécharger",
    TextKey.DOWNLOAD_SIZE to "Télécharger {0}",
    TextKey.DOWNLOADING to "Téléchargement…",
    TextKey.DOWNLOAD_AGAIN to "Télécharger à nouveau",
    TextKey.DOWNLOAD_DIFFICULTY to "Télécharger les données de difficulté des mots",
    TextKey.DOWNLOAD_DICTIONARY to "Télécharger le dictionnaire hors ligne",
    TextKey.DICTIONARY_NOT_PUBLISHED to "Lekto ne publie pas encore de dictionnaire hors ligne pour cette langue.",
    TextKey.SIZE_KILOBYTES to "{0} Ko",
    TextKey.SIZE_MEGABYTES to "{0} Mo",
    TextKey.SIZE_GIGABYTES to "{0} Go",
    TextKey.READER_LEVEL to "Niveau",
    TextKey.SET_READER_LEVEL to "Définir le niveau de lecture",
    TextKey.DICTIONARY_STATUS_NOT_INSTALLED to "Le dictionnaire hors ligne n'est pas installé.",
    TextKey.DICTIONARY_STATUS_READY to "Le dictionnaire hors ligne est installé.",
    TextKey.DICTIONARY_STATUS_INCOMPATIBLE to
        "Le dictionnaire hors ligne est au format {0}, mais cette application lit le format {1}.",
    TextKey.DICTIONARY_STATUS_CORRUPT to "Le dictionnaire hors ligne est endommagé.",
    TextKey.DIFFICULTY_STATUS_NOT_INSTALLED to "Les données de difficulté ne sont pas installées.",
    TextKey.DIFFICULTY_STATUS_READY to "Les données de difficulté sont installées.",
    TextKey.DIFFICULTY_STATUS_INCOMPATIBLE to
        "Les données de difficulté sont au format {0}, mais cette application lit le format {1}.",
    TextKey.DIFFICULTY_STATUS_CORRUPT to "Les données de difficulté sont endommagées.",

    // Attribution.
    TextKey.ATTRIBUTION_DICTIONARY_GRANT to
        "Les données du dictionnaire sont dérivées des contributeurs de Wiktionary, sous licence " +
        "CC BY-SA 4.0 (et GFDL à votre choix). Lekto n'est ni affilié à la Wikimedia Foundation ni à " +
        "Wiktionary, ni approuvé par eux.",
    TextKey.ATTRIBUTION_DICTIONARY_NOT_INSTALLED to
        "Le dictionnaire hors ligne n'est pas encore installé. Son attribution complète apparaîtra ici " +
        "une fois installé.",
    TextKey.ATTRIBUTION_CATALOGUE_GRANT to
        "Les entrées du Catalogue sont publiées par les sources du domaine public nommées ci-dessous. " +
        "Chaque entrée indique sa source et sa licence sur sa page.",
    TextKey.ATTRIBUTION_DIFFICULTY_GRANT to
        "Les données de difficulté des mots sont dérivées de wordfreq par Robyn Speer, sous licence " +
        "CC BY-SA 4.0. Lekto n'est ni affilié à wordfreq ni approuvé par lui.",
    TextKey.ATTRIBUTION_DIFFICULTY_NOT_INSTALLED to
        "Les données de difficulté des mots ne sont pas encore installées. Leur attribution complète " +
        "apparaîtra ici une fois installées.",
    TextKey.ATTRIBUTION_ICONS_GRANT to
        "Les icônes de l'interface viennent de Lucide (ISC), dont six dérivées de Feather (MIT) : " +
        "Copyright (c) 2026 Lucide Icons and Contributors, Copyright (c) 2013-present Cole Bemis. " +
        "La lettre de l'icône est le tracé d'un glyphe de Noto Serif (SIL OFL 1.1) : " +
        "Copyright 2022 The Noto Project Authors ; la police elle-même n'est pas embarquée dans " +
        "Lekto. Les notices complètes sont dans THIRD-PARTY-NOTICES.md, à la racine du projet.",
    TextKey.ATTRIBUTION_MODEL_GRANT to
        "La traduction hors ligne utilise un modèle que vous téléchargez à l'installation ; il " +
        "n'est pas intégré à Lekto. Son auteur, sa licence et sa source sont nommés ci-dessous.",
    TextKey.FIELD_SOURCE to "Source",
    TextKey.FIELD_DATA to "Données",
    TextKey.FIELD_LICENCE to "Licence",
    TextKey.FIELD_MODIFICATIONS to "Modifications",
    TextKey.FIELD_AUTHOR to "Auteur",

    // Messages.
    TextKey.MESSAGE_IMPORT_FAILED to "L'importation a échoué.",
    TextKey.MESSAGE_BOOK_DELETE_FAILED to "Le livre n'a pas pu être supprimé.",
    TextKey.MESSAGE_SAVED to "Enregistré.",
    TextKey.MESSAGE_VAULT_EXPORTED to "Coffre exporté. Conservez ce fichier en lieu sûr.",
    TextKey.MESSAGE_VAULT_IMPORTED to "Coffre importé. Vos livres et votre vocabulaire sont restaurés.",
    TextKey.MESSAGE_VAULT_EXPORT_FAILED to "Le coffre n'a pas pu être exporté.",
    TextKey.MESSAGE_NOT_A_VAULT to "Ce fichier n'est pas un export de coffre Lekto.",
    TextKey.MESSAGE_VAULT_UNREADABLE to
        "Ce fichier de coffre ne peut pas être lu par cette version de l'application.",
    TextKey.MESSAGE_VAULT_IMPORT_FAILED to "Le coffre n'a pas pu être importé.",
    TextKey.MESSAGE_PROVIDER_CONNECTED to "Le fournisseur a répondu. Votre modèle est prêt.",
    TextKey.MESSAGE_KEY_REMOVED to "Clé supprimée du stockage sécurisé.",
    TextKey.MESSAGE_SYNC_CONNECTED to "Le serveur a répondu. La synchronisation est prête.",
    TextKey.MESSAGE_SYNC_DISCONNECTED to "Déconnecté. Votre coffre reste sur cet appareil.",
    TextKey.MESSAGE_SYNC_NOT_CONFIGURED to "Ajoutez d'abord une adresse de serveur et un nom d'utilisateur.",
    TextKey.MESSAGE_SYNC_NO_PASSWORD to "Ajoutez d'abord le mot de passe d'application.",
    TextKey.MESSAGE_SYNC_PROBE_FAILED to "Impossible d'atteindre le serveur : {0}",
    TextKey.MESSAGE_SYNC_PROBE_FAILED_UNKNOWN to "Impossible d'atteindre le serveur : une erreur inconnue",
    TextKey.MESSAGE_SYNC_RUN_FAILED to "La dernière synchronisation ne s'est pas terminée : {0}",
    TextKey.MESSAGE_SYNC_RUN_FAILED_UNKNOWN to
        "La dernière synchronisation ne s'est pas terminée : une erreur inconnue",
    TextKey.MESSAGE_DICTIONARY_DOWNLOAD_FAILED to "Le téléchargement du dictionnaire a échoué.",
    TextKey.MESSAGE_DIFFICULTY_DOWNLOAD_FAILED to "Le téléchargement a échoué.",
    TextKey.MESSAGE_LANGUAGES_LOAD_FAILED to "La liste des langues n'a pas pu être chargée.",

    // The last sync's outcome.
    TextKey.REPORT_SYNCED to "Synchronisé : {0}.",
    TextKey.REPORT_NOTHING to "Rien n'a été synchronisé.",
    TextKey.REPORT_UP_TO_DATE to "Tout était déjà à jour.",
    TextKey.REPORT_DOWNLOADED to "{0} téléchargé(s)",
    TextKey.REPORT_UPLOADED to "{0} envoyé(s)",
    TextKey.REPORT_REMOVED to "{0} supprimé(s)",
    TextKey.REPORT_CARRIED_ONE to "{0} original de livre transporté",
    TextKey.REPORT_CARRIED_MANY to "{0} originaux de livres transportés",
    TextKey.REPORT_RESYNCED to "Cet appareil était absent depuis longtemps ; il est reparti du serveur.",
    TextKey.REPORT_UNSETTLED to
        "Certaines modifications n'ont pas pu être réglées ; elles seront réessayées la prochaine fois.",

    // Domain outcomes.
    TextKey.CORE_SECRET_UNAVAILABLE to "Le stockage sécurisé n'est pas disponible sur cet appareil.",
    TextKey.CORE_LLM_INCOMPLETE to "Choisissez un fournisseur et un modèle avant de tester la connexion.",
    TextKey.CORE_LLM_UNREACHABLE to
        "Le fournisseur n'a pas pu être atteint. Vérifiez votre connexion et l'URL de base.",
    TextKey.CORE_LLM_REJECTED_KEY to "Le fournisseur a refusé la clé API.",
    TextKey.CORE_LLM_NOT_FOUND to
        "Le fournisseur n'a pas de point d'accès à cette adresse. Vérifiez l'URL de base.",
    TextKey.CORE_LLM_RATE_LIMITED to "Le fournisseur limite le débit. Réessayez bientôt.",
    TextKey.CORE_LLM_BAD_REQUEST to "Le fournisseur a refusé la requête. Vérifiez le nom du modèle.",
    TextKey.CORE_LLM_UNKNOWN_MODEL to "Le fournisseur ne propose pas ce modèle. Vérifiez le nom du modèle.",
    TextKey.CORE_LLM_MISSING_SESSION to
        "Le fournisseur exige que l'application identifie sa session. Mettez à jour l'application ou " +
        "choisissez un autre fournisseur.",
    TextKey.CORE_LLM_NO_FUNDS to
        "Le compte du fournisseur ne peut pas payer la requête. Vérifiez votre facturation.",
    TextKey.CORE_LLM_SERVER_ERROR to "Le fournisseur a répondu par une erreur. Réessayez bientôt.",
    TextKey.CORE_MODELS_INCOMPLETE to "Choisissez un fournisseur avant de charger ses modèles.",
    TextKey.CORE_MODELS_MISSING_KEY to "Saisissez votre clé API pour charger les modèles de ce fournisseur.",
    TextKey.CORE_MODELS_UNSUPPORTED to "Ce fournisseur ne liste pas ses modèles. Saisissez le nom du modèle.",
    TextKey.CORE_MODELS_EMPTY to "Ce fournisseur n'a listé aucun modèle. Saisissez le nom du modèle.",
    TextKey.CORE_DICTIONARY_NOT_INSTALLED to "Le dictionnaire hors ligne n'est pas encore installé.",
    TextKey.CORE_DICTIONARY_UNKNOWN_LANGUAGE to
        "La langue de ce livre n'est pas connue ; le dictionnaire hors ligne ne peut pas être interrogé.",
    TextKey.CORE_SPEECH_UNKNOWN_LANGUAGE to
        "La langue de ce livre n'est pas connue ; aucune voix n'est disponible.",
    TextKey.CORE_SPEECH_NO_ENGINE to "Aucun moteur vocal n'est disponible sur cet appareil.",
    TextKey.CORE_SPEECH_FAILED to "Le moteur vocal n'a pas pu prononcer ce mot.",
    TextKey.CORE_SPEECH_STARTING to "Le moteur vocal démarre encore. Réessayez dans un instant.",
    TextKey.END_OF_BOOK_WORDS_ONE to "1 mot de ce livre",
    TextKey.END_OF_BOOK_WORDS_MANY to "{0} mots de ce livre",
    TextKey.END_OF_BOOK_WORDS_KNOWN_ONE to "1 désormais connu",
    TextKey.END_OF_BOOK_WORDS_KNOWN_MANY to "{0} désormais connus",
    TextKey.SEE_THE_WORDS to "Voir les mots",
    TextKey.LOOKUP_STATE_SAVED to "Enregistré · {0}",
    TextKey.LOOKUP_STATE_LIKELY to "Probablement {0}",
    TextKey.LOOKUP_STATE_NOT_SAVED to "Non enregistré",
    TextKey.LOOKUP_STATE_FAILED to "Impossible d'enregistrer",
    TextKey.LOOKUP_INSTALL_DICTIONARY to "Installer le dictionnaire hors ligne",

    // Envoyer un mot enregistré vers Anki (issue #344 ; ticket #350).
    TextKey.ANKI_SEND to "Envoyer à Anki",
    TextKey.ANKI_SENT to "Ajouté à Anki",
    TextKey.ANKI_ALREADY_THERE to "Déjà dans ce paquet",
    TextKey.ANKI_FALLBACK to "Pas de contexte : carte de reconnaissance créée.",
    TextKey.ANKI_FAILED to "L'envoi vers Anki a échoué.",
    TextKey.ANKI_FAILED_UNAVAILABLE to "AnkiDroid n'est pas disponible.",
    TextKey.ANKI_FAILED_PERMISSION to "L'accès à AnkiDroid n'a pas été autorisé.",
    TextKey.ANKI_FAILED_INCOMPATIBLE to "Le type de note Lekto dans Anki n'est pas compatible.",
    TextKey.ANKI_DECK to "Paquet {0}",
    TextKey.ANKI_DECKS_ONE to "1 paquet",
    TextKey.ANKI_DECKS to "{0} paquets",
    TextKey.ANKI_APP_UNAVAILABLE to "Application non disponible",
    TextKey.ANKI_API_DISABLED to "API AnkiDroid désactivée",
    TextKey.ANKI_SELECTED_COUNT_ONE to "1 sélectionné",
    TextKey.ANKI_SELECTED_COUNT to "{0} sélectionnés",
    TextKey.ANKI_SEND_COUNT to "Envoyer ({0})",
    TextKey.ANKI_SELECT_ALL to "Tout sélectionner",
    TextKey.ANKI_FILTERED_COUNT_ONE to "1 mot filtré",
    TextKey.ANKI_FILTERED_COUNT to "{0} mots filtrés",
    TextKey.ANKI_SELECTION_HINT to "Appui long pour sélectionner des mots.",
    TextKey.ANKI_SELECT to "Sélectionner",
    TextKey.ANKI_DESELECT to "Désélectionner",
    TextKey.ANKI_EXIT_SELECTION to "Terminer",
    TextKey.ANKI_RESULT_TITLE to "Envoi terminé",
    TextKey.ANKI_RESULT_ADDED_ONE to "1 ajouté",
    TextKey.ANKI_RESULT_ADDED to "{0} ajoutés",
    TextKey.ANKI_RESULT_SKIPPED_ONE to "1 déjà dans ce paquet",
    TextKey.ANKI_RESULT_SKIPPED to "{0} déjà dans ce paquet",
    TextKey.ANKI_RESULT_FAILED_ONE to "1 échec",
    TextKey.ANKI_RESULT_FAILED to "{0} échecs",
    TextKey.ANKI_RESULT_ANNOUNCED to "{0} ajoutés, {1} déjà dans ce paquet, {2} échecs.",
    TextKey.ANKI_RESULT_FALLBACK_ONE to "1 mot sans contexte a utilisé une carte de reconnaissance.",
    TextKey.ANKI_RESULT_FALLBACK to "{0} mots sans contexte ont utilisé des cartes de reconnaissance.",
    TextKey.ANKI_RESULT_FALLBACK_ANNOUNCED to
        "{0} ajoutés, {1} déjà dans ce paquet, {2} échecs, {3} sans contexte en reconnaissance.",
    TextKey.SECTION_ANKI to "Anki",
    TextKey.ANKI_CARDS_TITLE to "Cartes créées",
    TextKey.ANKI_CARDS_BOTH to "Les deux",
    TextKey.ANKI_CARDS_BOTH_DETAIL to "Reconnaissance et contexte",
    TextKey.ANKI_CARDS_RECOGNITION to "Reconnaissance",
    TextKey.ANKI_CARDS_RECOGNITION_DETAIL to "Le mot, puis la traduction",
    TextKey.ANKI_CARDS_CONTEXT to "Contexte",
    TextKey.ANKI_CARDS_CONTEXT_DETAIL to "La phrase à trous",
    TextKey.ANKI_TARGET_DECK to "Paquet cible",
    TextKey.ANKI_TARGET_DECK_NOTE to
        "Un paquet par langue de lecture, nommé d'après son endonyme. Aucune modification possible en v1.",
    TextKey.ANKI_NOTE_TYPE to "Type de note",
    TextKey.ANKI_NOTE_TYPE_VALUE to "Lekto · 6 champs",
    TextKey.ANKI_SETTINGS_NOTE to
        "Le choix s'applique aux nouveaux envois ; les notes existantes ne sont pas modifiées.",
    TextKey.ANKI_NO_READING_LANGUAGE to
        "Aucune langue de lecture pour l'instant : le paquet cible apparaîtra après votre premier livre.",

    // The app's one live region (issue #339).
    TextKey.ANNOUNCE_READING to "Lecture de {0}",
    TextKey.ANNOUNCE_THEME to "Thème : {0}",

    // First launch: the guide's five screens.
    TextKey.GUIDE to "Guide",
    TextKey.GUIDE_SKIP to "Passer",
    TextKey.GUIDE_CONTINUE to "Continuer",
    TextKey.GUIDE_LANGUAGE_TITLE to "Quelle langue voulez-vous lire en premier ?",
    TextKey.GUIDE_LANGUAGE_INTRO to
        "Nous préparons l'application en fonction de votre langue cible. " +
        "Vous pourrez en ajouter d'autres plus tard.",
    TextKey.GUIDE_PAGE_PLAIN_TITLE to "Lekto revoit votre façon de découvrir une nouvelle langue",
    TextKey.GUIDE_PAGE_PLAIN_INTRO to "Voici une page comme vous avez l'habitude de la lire.",
    TextKey.GUIDE_PAGE_COLOURED_TITLE to "Plus vous savez, moins il y a de couleur",
    TextKey.GUIDE_PAGE_COLOURED_INTRO to
        "Lekto colore les mots à partir de votre niveau de maîtrise de votre langue cible.",
    TextKey.GUIDE_TAP_TITLE to "Touchez un mot : découvrez sa signification",
    TextKey.GUIDE_TAP_INTRO to "Apprenez et enrichissez votre vocabulaire.",
    TextKey.GUIDE_LEVEL_TITLE to "Quel est votre niveau en {0} ?",
    TextKey.GUIDE_LEVEL_INTRO to "Il colore vos livres. Changez-le : la page change.",
    TextKey.GUIDE_START_READING to "Commencer à lire",
    TextKey.GUIDE_DOWNLOAD_ASSETS to "Table et dictionnaire · {0}",
    TextKey.GUIDE_DOWNLOAD_TITLE to "Table et dictionnaire",
    TextKey.GUIDE_DOWNLOAD_BACKGROUND to "{0} en arrière-plan",
    TextKey.GUIDE_DOWNLOAD_PREPARING to "Préparation du téléchargement",
    TextKey.GUIDE_DOWNLOAD_STOP to "Arrêter",
    TextKey.GUIDE_DOWNLOAD_INSTALLED to "Installés",
    TextKey.GUIDE_DOWNLOAD_STOPPED to "Arrêté",
    TextKey.GUIDE_DOWNLOAD_FAILED to "Le téléchargement ne s'est pas terminé. Vérifiez votre connexion.",
    TextKey.GUIDE_DOWNLOAD_UNAVAILABLE to "Les données de langue sont inaccessibles. Vérifiez votre connexion.",
    TextKey.GUIDE_DOWNLOAD_REFUSED to
        "Cette version ne comprend pas les données de langue publiées. Mettez l'application à jour.",
    TextKey.GUIDE_DOWNLOAD_LANGUAGE_NOT_OFFERED to "Cette langue n'est pas encore publiée.",
    TextKey.GUIDE_DOWNLOAD_RETRY to TRY_AGAIN_TEXT,
    TextKey.GUIDE_DOWNLOAD_RESUME to "Reprendre",
    TextKey.GUIDE_LEVEL_NOT_SET to "Votre niveau de lecture n'est pas encore défini. Réglages ▸ Langues.",
    TextKey.GUIDE_BAND_A1 to "Débutant",
    TextKey.GUIDE_BAND_A2 to "Élémentaire",
    TextKey.GUIDE_BAND_B1 to "Intermédiaire",
    TextKey.GUIDE_BAND_B2 to "Avancé",
    TextKey.GUIDE_BAND_C1 to "Autonome",
    TextKey.GUIDE_BAND_C2 to "Maîtrise",
    TextKey.GUIDE_BAND_A1_LINE to "phrases simples.",
    TextKey.GUIDE_BAND_A2_LINE to "textes courts.",
    TextKey.GUIDE_BAND_B1_LINE to "un roman.",
    TextKey.GUIDE_BAND_B2_LINE to "la presse.",
    TextKey.GUIDE_BAND_C1_LINE to "la littérature.",
    TextKey.GUIDE_BAND_C2_LINE to "tout.",
)

private val FrenchLanguageNames: Map<String, String> = mapOf(
    "ar" to "arabe",
    "cs" to "tchèque",
    "da" to "danois",
    "de" to "allemand",
    "el" to "grec",
    "en" to "anglais",
    "es" to "espagnol",
    "fi" to "finnois",
    "fr" to "français",
    "he" to "hébreu",
    "hi" to "hindi",
    "hu" to "hongrois",
    "id" to "indonésien",
    "it" to "italien",
    "ja" to "japonais",
    "ko" to "coréen",
    "nl" to "néerlandais",
    "no" to "norvégien",
    "pl" to "polonais",
    "pt" to "portugais",
    "ro" to "roumain",
    "ru" to "russe",
    "sv" to "suédois",
    "th" to "thaï",
    "tr" to "turc",
    "uk" to "ukrainien",
    "vi" to "vietnamien",
    "zh" to "chinois",
)
