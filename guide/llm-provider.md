# LLM provider and privacy

You can connect your own **LLM provider** to translate a selected phrase or
sentence in context, directly from the device. Lekto asks it for your
**Translation language** (chosen on the **Languages** surface). You can also run
the **Offline translator** instead, with no account and no network; the two sit
beside each other in **Settings → Translation**.

## Bring your own key

Lekto is bring-your-own-key: you connect one provider with your own **API key**.
There is no Lekto server in between — Lekto calls the provider directly. Any
service that speaks the OpenAI chat-completions API works through the **Custom**
preset.

## Your key stays secret

Your API key is kept in the platform's **Secret store** (the keychain or keystore
on your device). It never enters the **Vault**, never appears in an export, and
never appears in a log.

The provider's name, model and base URL are app-private settings outside the Vault.
Because the key is device-local, you configure the provider again on each new
device.

## Choosing the model

Open **Settings → Translation** and choose the **Your provider** row under the
segmented control. Pick your provider first: Lekto
asks it for the models it offers and lists them, so you never type a name from
memory. Then open the **Model** field — its list drops straight out of the field,
and you can still type a name yourself. The model applies as you choose it. If you
have just entered your API key, opening the field fetches the list with that key.
The list is device-local and is not stored in your Vault.

The key is the one thing the screen does not write as you type: press
**Connection**. Lekto tests the provider first and stores the key only when it
answers, so a wrong key never replaces a working one. Once a key is stored, the
field shows masked dots instead of staying empty; type a new key to replace it.

OpenCode Zen and OpenCode Go publish their list, so it loads without a key. A
provider that has no model list — or answers in a way Lekto cannot read — is
reported inline, and the **Model** field stays for you to type the name instead. If
your provider needs a key, a discreet note under the field reminds you to enter it.

## Testing the connection

**Connection** checks that a provider works before you rely on it. A rejected key
is reported inline, and nothing is stored.

## The offline translator

The **Offline translator** answers a selected phrase without a provider, an
account or a network. It is a model Lekto downloads once into its own private
storage, outside your **Vault**, so it never appears in an export or a sync
payload. At launch the model is **Hy-MT3-1.8B**, about 1.26 GB, with 102
languages and the Apache-2.0 licence; the model card names its author, licence
and source.

Open **Settings → Translation**. A segmented control offers **Offline
translator** and **Your provider**, with two configuration rows below it. The
offline row waits for the model: open it to reach the **Offline model** screen and
install the model first with **Download 1.26 GB**. The download shows how far it
has come, keeps what it has when the connection drops, and resumes on **Try
again**. When the bytes arrive, the screen says **Checking the file…** while Lekto
verifies them, then **Installed**, and the row under Translation carries that same
short status. A download that was interrupted or damaged says so; **Delete**
removes the file and reclaims the space whenever you want it back.

The model needs a device with 5 GB of memory. Below that floor the model screen
reads **Unavailable on this device.** and offers no download, while the row under
Translation reads **Not available on this device**; the model could not run there. Word lookup is untouched: a single word still comes from the
**Dictionary pack**.

The **Offline translator** is offered on Android and on the desktop client's
**Linux x86-64, Windows x86-64 and macOS arm64** builds. A **macOS Intel** Mac and
a Linux arm64 source build cannot load the engine runtime this build ships: there
**Settings → Translation** still shows the segmented control and the provider row,
but the offline row is inert and reads **Not available on this device**, and no
model can be downloaded; use your **LLM provider** or the translation shortcut
there. See [Lekto on the desktop](/desktop).

Installing the model for the first time selects the **Offline translator** for
you; after that your own choice is kept. Deleting the model hands answering back
to your provider only when one is configured — with no key, the panel says the
model is missing and offers the ways to get an answer back. Removing the provider
hands answering back to an installed model in the same way; when the other engine
is not ready, the stored choice stays and neither segment is selected.

The model card names the model's author and its licence before you download
anything, and the **Attribution** screen in Settings lists the model, its licence
and its source whether or not it is installed. The weights belong to their author
and are downloaded when you install the model, not bundled with Lekto.

The lookup panel names the engine that answered — `Offline translator` or your
provider's name — and the answer follows that line directly. The offline header
shows the whole sentence it translated in a smaller serif, with only your selected
part in bold, and a **Why the whole sentence?** action explains that a word's
meaning depends on its context; a provider keeps the phrase.

## When no provider is connected

You do not need a key to look a phrase up. With no provider connected and no
offline model installed, the panel offers a **Translation shortcut**: an outbound
link that opens an external translation service with your selected phrase already
filled in. Like a **Dictionary shortcut**, Lekto never embeds or scrapes the
service. See [Settings and FAQ](/settings-and-faq) for where to connect a
provider or install the offline model.

The shortcut translates into your **Translation language**, so it appears once you
have chosen one on the **Languages** surface.

## Closing the panel

Close the translation panel with its close icon, or by tapping the page outside
it. A tap outside the panel only closes it: it does not look up the word under
your finger or turn the page.
