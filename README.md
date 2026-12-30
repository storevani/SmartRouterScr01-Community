# Smart Router SCR01

**English** · [Tiếng Việt](README.vi.md)

![Overview, Lock screen, Speed and Apps in Smart Router on the SCR01](docs/readme/en/banner.jpg)

**Your Samsung SCR01 has a screen. Why use it only to share Wi-Fi?**

Smart Router turns that screen into a clear dashboard. See at a glance how fast your network is, how strong the signal is, who is using your Wi-Fi and how much data you have left. The lock screen earns its place too, with a calendar, weather, Wi-Fi and data. On a rooted device you can also send and receive text messages, including OTP codes.

The app is free. You install it from a Windows PC over a USB cable. No coding, no commands to type.

### [⬇ Download the Toolbox for Windows](https://github.com/storevani/SmartRouterScr01-Community/releases/latest)

Pick the file named `SCR01-Toolbox`. If you already know how to install an APK, pick `SmartRouter-SCR01` instead.

**[👥 Join the Facebook group](https://www.facebook.com/share/g/1MNCpGcy7r/)** to get new updates and help from other members.

[Features](#features) · [Install](#install) · [Root](#root) · [SMS](#sms) · [How to use](#use) · [Updates](#update) · [Help](#help) · [Sponsor](#sponsor)

<a id="features"></a>
## What can it do?

| | No root needed | Root needed |
|---|---|---|
| **Network** | Live speed, speed test, latency test | Turn Wi-Fi on and off, change its name, password and band, show a QR code to join |
| **USB** | | Share the SIM connection with a computer over the USB cable |
| **Signal** | A signal score that helps you find the best spot | |
| **SIM** | Track data usage and set a limit | Send and receive SMS and OTP codes |
| **VPN** | Use NetBird or Tailscale on the device | Share your private network with devices on the Wi-Fi |
| **Battery** | See battery level and temperature, change brightness | Hold the charge near 70, 80 or 90% when plugged in all day |
| **Lock screen** | Three styles, your own picture, clock, calendar, weather, data | Number of devices on the Wi-Fi, appears right away when you lock from any app |
| **Look** | New Year 2027, Lunar New Year, Christmas and Classic themes. English and Vietnamese | |

### New Year 2027, light and dark

<p align="center">
<img src="docs/readme/en/home.jpg" width="31%" alt="New Year 2027 theme, light">
<img src="docs/readme/en/home-dark.jpg" width="31%" alt="New Year 2027 theme, dark">
<img src="docs/readme/en/theme.jpg" width="31%" alt="Choosing a theme">
</p>

### A lock screen you can use

Pick up the device and see the time, calendar, weather, devices on your Wi-Fi and today's data without unlocking. Choose from three styles, with your own picture behind them if you like. [How to turn it on](#lock)

![Three lock screen styles: Glass cards, Big picture and Board](docs/readme/en/lock.jpg)

### Upright or on its side

<p align="center"><img src="docs/readme/en/home-wide.jpg" width="75%" alt="New Year 2027 theme with the device on its side"></p>

### Handy tools

<p align="center">
<img src="docs/readme/en/signal.jpg" width="31%" alt="Finding the best spot for signal">
<img src="docs/readme/en/battery.jpg" width="31%" alt="Charge limit and brightness">
<img src="docs/readme/en/usb.jpg" width="31%" alt="Sharing the connection with a computer over USB">
</p>

<a id="install"></a>
## Install

**You need:** a **Samsung SCR01** (Android 11), a PC with Windows 10 or 11, a USB cable that carries data, and Internet access. The app is made for the SCR01 only. Do not install it on other devices.

![The first page of the Toolbox](docs/readme/en/toolbox.png)

1. **Open the Toolbox.** Create a folder, for example `Documents\SCR01`, move the downloaded file into it and open it. Choose **EN** at the bottom left if needed, then click **Start setup**.
2. **Set up ADB.** This is Google's tool that lets the PC talk to the SCR01. Read the terms, accept them and wait for the download.
3. **Turn on USB debugging on the SCR01.** Go to **☰ → About (概要) → Status (ステータス)** and turn on **USB Debugging**. If you do not see it, tap the **IMEI** line 10 times ([guide with pictures, in Japanese](https://note.com/asr2003/n/nfea847d711f8)). Plug in the cable, check the connection in the Toolbox and accept the request on the SCR01.
4. **Root and VPN.** You can skip both and come back later.
5. **Install Smart Router.** Start the install and wait for the app to open on the SCR01.
6. **Make it your home screen, if you like.** The Home button then opens Smart Router. You can go back to the Samsung home screen at any time from the same step.

Done! You can now turn off USB debugging and unplug the cable.

> **Does Windows warn you about an unrecognized app?** The Toolbox does not have a paid Microsoft certificate, so this can happen. Only use files from the download page above. To be sure, run `Get-FileHash` on the file and compare it with [SHA256SUMS.txt](https://github.com/storevani/SmartRouterScr01-Community/releases/latest/download/SHA256SUMS.txt).

**Want other apps on the SCR01?** Open **Install an APK** in the Toolbox and drop the `.apk` file there.

<a id="root"></a>
## Root

Root is full access to the device. Smart Router needs it to control Wi-Fi, SMS, USB sharing and charging. Everything in the "No root needed" column works without it.

The device is rooted with [SCRoot](https://github.com/hackintoanetwork/SCRoot), a tool by another author. The Toolbox does not root the device for you. Follow the author's guide exactly. The notes below come from my own use.

### Before you root

- **Know the risks.** SCRoot exploits a flaw in the system. The device may freeze, restart by itself or lose data, and your warranty may be affected. Root also weakens Android's protection. Do not do it on a device owned by your company or rented from a carrier.
- **Check the software version.** I have only tested **SCR01KDU1AVK2**. On another version, go ahead only if the SCRoot author says it is supported.
- **Download only from the author's page**, under Releases. Do not use files passed around in chats or unreleased test builds.
- **Charge above 50%**, back up what you need, and keep the Samsung home screen as the default while rooting.

### Give Smart Router access

1. After rooting, open **KernelSU Next → Superuser** on the SCR01, find **Smart Router Scr01** and allow it.
2. Go back to Smart Router. **Root** on the Overview screen should say **Ready**.
3. Only give root access to apps you know well.

### After rooting, at every startup

- **Do not tap anything for about 20 to 30 seconds.** The Samsung screen shows first while the device gets root access, then Smart Router opens. Tapping too early can make rooting fail. Sometimes access takes up to 3 minutes to be ready.
- **Root is temporary** and is lost when the device turns off. SCRoot does it again at startup if you leave the automatic option on. Now and then that fails, and a restart usually fixes it.
- **If the device freezes or the screen shows garbled colors** in the first minutes, hold the power button to turn it off, then start it again.
- **Do not remove or disable the original Samsung home screen.** SCRoot needs it at startup.
- **Do not update the system software** until you know SCRoot still supports the new version.

<a id="sms"></a>
## Text messages and OTP codes

The SCR01 normally cannot use text messages because the feature is turned off. The **SCR01 SMS** module turns it back on. It is built to work with most carriers around the world.

| Carrier | Result |
|---|---|
| Viettel (Vietnam) | Sending and receiving work |
| MobiFone (Vietnam) | Sending and receiving work |
| VinaPhone (Vietnam) | Sending and receiving work |
| Rakuten Mobile (Japan) | Sending and receiving work |

Is your carrier not working yet? [Contact me](https://www.facebook.com/huntercomeback123) or [open an issue](https://github.com/storevani/SmartRouterScr01-Community/issues) with your carrier and country, and I will look into a fix.

**You need:** a rooted device, system software **SCR01KDU1AVK2**, and a SIM that supports text messages.

![The SMS page in the Toolbox](docs/readme/en/toolbox-sms.png)

1. In the Toolbox, finish the USB connection step, then open **SMS** on the left.
2. Install the SMS module, then restart the SCR01 from the same page.
3. Wait 3 to 5 minutes. The first time, the device needs Internet to download the Fossify Messages app.
4. Check the status on the same page. When it says the device is ready, ask someone to text you.

Read and send messages in **Apps → Messages**. You do not need to install the module again after changing the SIM. After a restart or a SIM change, wait about 3 minutes before asking for an OTP code.

To remove it, uninstall the module in **KernelSU Next → Modules** and restart. The device goes back to how it was.

<a id="use"></a>
## How to use

### Language

The app asks for your language the first time you open it. To change it later, tap **VI / EN** at the top of **Apps**. The Toolbox has the same switch at the bottom left.

### Overview

The chart shows how much the SIM is downloading and uploading right now. The button at the top right switches between upright and sideways. When the signal is weak you will see **Try another spot**. Tap it to look for a better place.

### Find the best spot

Go to **Apps → Find signal**. Leave the device still for about 30 seconds in each place and compare the scores. Near a window is often better than the corner of a room. A high score means a healthy signal. For real speed, use the **Speed** tab.

### Wi-Fi

- **On and off:** use the **Hotspot** switch on Overview. It uses the 5 GHz band.
- **Name, password and band:** go to **Network → Hotspot**. Connected devices drop off for a moment.
- **Let a guest in:** tap **QR code** and let them scan it. The code holds your password, so do not post it online.
- **See who is connected:** go to **Network → Devices**.
- **An older device cannot see the Wi-Fi?** It may not support 5 GHz. Switch to 2.4 GHz.

### Share over USB

1. Connect the SCR01 to a computer with a cable that carries data.
2. Go to **Network → USB sharing** and turn on **Share the network with a computer**.
3. Wait a few seconds. The computer then uses the SIM connection through the cable.
4. When you are done, turn it off before you unplug the cable.

On a rooted device, use this switch instead of Samsung's own USB switch, which can leave the USB port stuck.

### Speed test

| Type | Uses up to | Good for |
|---|---:|---|
| Saver | 55 MB | A quick look |
| Standard | 280 MB | Comparing two places |
| Fast network | 1 GB | Strong 5G and a big data plan |

The test uses your SIM data. A high **Under load** number means video calls and games may stutter while someone is downloading.

### SIM data

Go to **Apps → Data usage** to see what you have used. Set your limit and the day your plan starts. The numbers are a guide. Your carrier's app has the exact figures.

### Plugged in all day

Go to **Apps → Battery & screen** and set **Charge limit** to 80%. The battery lasts longer when it is not kept at 100%.

### VPN and private networks

Install NetBird or Tailscale from the Toolbox, then sign in and turn on the VPN on the SCR01. To let phones and computers on the Wi-Fi reach your private network too, turn on VPN sharing in the **Network** tab.

While sharing is on, **every device** on the Wi-Fi can reach your private network, so turn it on only if you trust them all. Internet traffic still goes through the SIM. Turn sharing off before you change VPNs or update the app.

<a id="lock"></a>
### Lock screen

<p align="center"><img src="docs/readme/en/lockset.jpg" width="31%" alt="Lock screen settings"></p>

Go to **Apps → Lock screen**, turn on **Smart Router lock screen** and pick the style you like.

- **Background:** tap **Choose picture** to use one from the device, or **From theme** for the built-in artwork. If the SCR01 has no pictures yet, copy one from a computer into its **Download** folder.
- **Weather:** tap **Choose a city**, type a name and pick it from the list. The app does not use GPS.
- **What to show:** Wi-Fi and signal, data, lunar date and the number of new messages each have a switch. The message card only counts, it never shows text, and it needs Smart Router turned on under **Notification access**.

**Show when locking from any app**

Normally this lock screen only appears if Smart Router was open when the screen turned off. To see it from every app:

1. In **Apps → Lock screen**, scroll down and turn on **Show when locking from any app**.
2. Tap **Open the permission**. Android opens **Display over other apps**.
3. Tap **Smart Router Scr01** and turn on **Allow display over other apps**.
4. Go back to Smart Router, then lock the device from another app to try it. Swipe up and you return to the app you were using.

You only do this once. While it is on, Smart Router keeps one small line in your notifications, which is normal. Changed your mind? Turn off the switch from step 1. If the device has a PIN or pattern, Android still asks for it as before.

After a restart this lock screen needs a few minutes before it runs, about 5 at most. Until then you see the Samsung lock screen.

This lock screen does not show notifications from other apps. Swipe up to unlock first when you want to read them.

### Themes and backup

- **Theme:** choose New Year 2027, Lunar New Year, Christmas or Classic. Turn off **Motion effects** if you prefer a still picture.
- **Quick profiles:** change brightness and battery saving in one tap.
- **Backup:** save your settings to a file.
- **Client TTL:** for people who know they need it. It is off by default. Some data plans limit hotspot use, so check your terms.

<a id="update"></a>
## Updates

**On the SCR01:** go to **Apps → Updates**. When there is a new version, download it and install. The first time, Android asks for permission to install apps. If the connection drops, the download continues where it stopped.

**From a PC:** open **Updates** in the Toolbox. It checks for new versions of both the Toolbox and Smart Router.

![The Updates page in the Toolbox](docs/readme/en/toolbox-update.png)

Your data and settings are kept. The app only accepts versions signed by the author, so a changed file is refused.

<a id="help"></a>
## Something not working?

### Installing and the cable

| Problem | Try this |
|---|---|
| Windows warns you when opening the Toolbox | Only use files from the download page. You can compare the SHA-256 as described under Install. |
| The Toolbox cannot find the SCR01 | Try another cable (many only charge) or USB port, and plug straight into the PC. Install the [Samsung USB driver](https://developer.samsung.com/android-usb-driver). |
| It says USB access is not allowed | Unlock the SCR01, accept USB debugging and check again. |
| It will not install because the signature is different | The device has a version from another source. Do not remove it yet or you may lose data. Make a backup and contact me. |

### Root

| Problem | Try this |
|---|---|
| **Automatic root failed** | Restart, let the device settle and do not tap while the Samsung screen is showing. |
| Root is not ready | Wait about 3 minutes. Check that Smart Router is still allowed in **KernelSU Next → Superuser**. If it still fails, restart. |
| Smart Router does not appear after startup | Wait 1 to 2 minutes, then press Home. Check that Smart Router is the home screen (Toolbox, step 7). |
| Connecting the SCR01 to another Wi-Fi turns off after a few seconds | A known issue in SCRoot 1.1.1. The hotspot still works. Wait for a new release from the author. |
| Samsung's USB tethering drops the connection and the switch is greyed out | Common on a rooted device. Use **Network → USB sharing** in Smart Router. If the port is already stuck, tap **Recover the USB port**, or restart. |
| The PC loses the device after you toggle USB debugging or change the USB mode | Restart the SCR01. |

### Signal, Wi-Fi and messages

| Problem | Try this |
|---|---|
| Samsung asks you to choose 2.4 or 5 GHz after a restart | Choose 5 GHz. This can appear when the device had no root the last time it was on. |
| The hotspot will not start | Turn it off and on again. If 5 GHz is not allowed where you are, choose 2.4 GHz. |
| An older device cannot see the Wi-Fi | Switch the hotspot to 2.4 GHz. |
| Slow network, weak signal | Use **Find signal** to pick a better spot, then test the speed again. |
| Text messages do not arrive | Wait 3 minutes after a restart or a SIM swap, then check the status in the Toolbox. Try the SIM in another phone. |
| Sending says the service is unavailable | Check the module status as above and restart. If it still fails, send me the carrier name and country. |

### Other

| Problem | Try this |
|---|---|
| Locking from another app still shows the Samsung screen | Turn on **Show when locking from any app** and allow the permission, see [Lock screen](#lock). Right after a restart, wait about 5 minutes. |
| No weather on the lock screen | Choose a city in **Apps → Lock screen** and check the Internet. |
| There is no Bluetooth | The device software has Bluetooth turned off. Smart Router cannot turn it on. |
| The speed test says there is a limit | The test server is blocking too many tests for now. Wait a few minutes. |
| You want the Samsung home screen back | Use the **Home screen** step in the Toolbox. |

Still stuck? Ask in the [Facebook group](https://www.facebook.com/share/g/1MNCpGcy7r/), or [report it here](https://github.com/storevani/SmartRouterScr01-Community/issues). Say what you did and what the device showed. Please hide your IMEI, phone number, passwords, Wi-Fi QR code and messages in any screenshot.

<a id="sponsor"></a>
## ♥ Support Smart Router

Smart Router is free. If it works well for you, a one-time sponsorship of any size is welcome. Bug reports, test results from your carrier and telling a friend help a lot too!

| GitHub Sponsors | Ko-fi |
|:---:|:---:|
| [<img src="docs/readme/en/qr-github.png" width="200" alt="QR code for GitHub Sponsors">](https://github.com/sponsors/cuongtb94) | [<img src="docs/readme/en/qr-kofi.png" width="200" alt="QR code for Ko-fi">](https://ko-fi.com/cuongtb94) |
| **[♥ github.com/sponsors/cuongtb94](https://github.com/sponsors/cuongtb94)** | **[☕ ko-fi.com/cuongtb94](https://ko-fi.com/cuongtb94)** |

**Author:** Cuong Nguyen · [luomdeal.com](https://luomdeal.com/) · [Facebook](https://www.facebook.com/huntercomeback123)

**Weather:** data by [Open-Meteo.com](https://open-meteo.com/) (CC BY 4.0).

**Thanks to:** [27Aaron](https://github.com/27Aaron/SCR01-SMS-Receive) for SMS Receive, the base of the SMS module ([MIT license](licenses/SCR01-SMS-Receive.txt)) · [hackintoanetwork](https://github.com/hackintoanetwork/SCRoot) for SCRoot · [Fossify](https://github.com/FossifyOrg/Messages) for the messaging app.
