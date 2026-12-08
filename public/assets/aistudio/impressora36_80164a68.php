<?php
// ============================================================
// BACKEND PHP: Pacote TSPL e Bitmap Integral (GoldenSky GS-MTP265)
// ============================================================

if (session_status() === PHP_SESSION_NONE) session_start();
if (empty($_SESSION['csrf_bitmap'])) {
    $_SESSION['csrf_bitmap'] = bin2hex(random_bytes(16));
}
$CSRF_BITMAP = $_SESSION['csrf_bitmap'];

if (file_exists(__DIR__ . '/bitmap_logo.php')) {
    require_once __DIR__ . '/bitmap_logo.php';
} else {
    $logo_empresa = [];
}

$logo_w = isset($logo_w) ? (int)$logo_w : 16;
$logo_h = isset($logo_h) ? (int)$logo_h : 128;
$logo_empresa = (isset($logo_empresa) && is_array($logo_empresa)) ? $logo_empresa : [];

if ($_SERVER['REQUEST_METHOD'] === 'POST' && isset($_POST['acao'])) {
    header('Content-Type: application/json; charset=utf-8');
    $acao = $_POST['acao'];
    $payloadBinario = '';

    $limparTexto = function ($str) {
        $s = trim((string)$str);
        $s = str_replace(['"', '\\'], ["'", '/'], $s);
        $s = preg_replace('/[^\x20-\x7E]/', ' ', $s);
        return $s;
    };

    $packBytes = function (array $bytes) {
        $out = '';
        foreach (array_chunk($bytes, 1024) as $chunk) {
            $out .= pack('C*', ...$chunk);
        }
        return $out;
    };

    $parseBitmapInput = function ($rawHex, $rawB64) {
        if (is_string($rawB64) && $rawB64 !== '') {
            $decoded = base64_decode($rawB64, true);
            if ($decoded !== false) {
                return array_values(unpack('C*', $decoded));
            }
        }
        if (!is_string($rawHex) || trim($rawHex) === '') {
            return null;
        }
        $hexArray = explode(',', $rawHex);
        $bytes = [];
        foreach ($hexArray as $h) {
            $h = trim($h);
            if ($h === '') continue;
            $h = preg_replace('/^0x/i', '', $h);
            if (!preg_match('/^[0-9A-Fa-f]{1,2}$/', $h)) {
                return false;
            }
            $bytes[] = hexdec($h) & 0xFF;
        }
        return $bytes;
    };

    if ($acao === 'calibrar') {
        $sizeH   = max(10, (int)($_POST['sizeH'] ?? 40));
        $sizeW   = max(10, (int)($_POST['sizeW'] ?? 50));
        $gapMm   = (float)($_POST['gapMm'] ?? 3);
        $dotsH   = (int)round($sizeH * 8);
        $dotsGap = (int)round($gapMm * 8);

        $payloadBinario .= "SIZE {$sizeW} mm, {$sizeH} mm\r\n";
        $payloadBinario .= "GAP {$gapMm} mm, 0 mm\r\n";
        $payloadBinario .= "GAPDETECT {$dotsH},{$dotsGap}\r\n";
        $payloadBinario .= "CLS\r\n";
    }
    elseif ($acao === 'ajustar') {
        $sizeW      = max(10, (int)($_POST['sizeW'] ?? 50));
        $sizeH      = max(10, (int)($_POST['sizeH'] ?? 40));
        $alturaReal = ($sizeH > 5) ? ($sizeH - 2) : $sizeH;
        $gapMm      = (float)($_POST['gapMm']     ?? 3);
        $gapOffset  = (float)($_POST['gapOffset'] ?? 0);
        $direction  = (int)($_POST['direction']   ?? 0);

        $payloadBinario .= "SIZE {$sizeW} mm, {$alturaReal} mm\r\n";
        $payloadBinario .= "GAP {$gapMm} mm, {$gapOffset} mm\r\n";
        $payloadBinario .= "SPEED 2\r\n";
        $payloadBinario .= "DENSITY 10\r\n";
        $payloadBinario .= "DIRECTION {$direction}\r\n";
        $payloadBinario .= "CLS\r\n";
    }
    elseif ($acao === 'logo') {
        $binLogo = !empty($logo_empresa) ? $packBytes($logo_empresa) : '';
        echo json_encode([
            'status' => 'ok',
            'logo'   => base64_encode($binLogo),
            'w'      => $logo_w,
            'h'      => $logo_h
        ]);
        exit;
    }
    elseif ($acao === 'imprimir') {
        $emp  = $limparTexto($_POST['empresa'] ?? 'Drabatec Service');
        $mod  = $limparTexto($_POST['modelo']  ?? 'Fab:LG');
        $peca = $limparTexto($_POST['peca']    ?? 'Mod:WD5245RA');
        $data = $limparTexto($_POST['data']    ?? 'Data:' . date('d.m.Y'));

        $eanBruto = preg_replace('/\D/', '', $_POST['ean'] ?? '');
        if (strlen($eanBruto) > 13) {
            $eanBruto = substr($eanBruto, 0, 13);
        }
        if (strlen($eanBruto) === 13) {
            $eanBruto = substr($eanBruto, 0, 12);
        }
        if (strlen($eanBruto) !== 12) {
            echo json_encode([
                'status' => 'erro',
                'msg'    => 'EAN deve ter 12 ou 13 dígitos (recebido: ' . strlen($eanBruto) . ').'
            ]);
            exit;
        }
        $ean = $eanBruto;

        $comLogo = isset($_POST['comLogo']) && $_POST['comLogo'] === 'true';

        $sizeW      = max(10, (int)($_POST['sizeW'] ?? 50));
        $sizeH      = max(10, (int)($_POST['sizeH'] ?? 40));
        $alturaReal = ($sizeH > 5) ? ($sizeH - 2) : $sizeH;
        $maxDotsW   = $sizeW * 8;
        $maxDotsH   = $alturaReal * 8;

        $gapMm      = (float)($_POST['gapMm']     ?? 3);
        $gapOffset  = (float)($_POST['gapOffset'] ?? 0);
        $direction  = (int)($_POST['direction']   ?? 0);

        $empX   = (int)($_POST['empX']   ?? 14);  $empY   = (int)($_POST['empY']   ?? 12);  $fontEmp  = $limparTexto($_POST['fontEmp']  ?? '2');
        $modX   = (int)($_POST['modX']   ?? 14);  $modY   = (int)($_POST['modY']   ?? 40);  $fontMod  = $limparTexto($_POST['fontMod']  ?? '2');
        $pecaX  = (int)($_POST['pecaX']  ?? 14);  $pecaY  = (int)($_POST['pecaY']  ?? 66);  $fontPeca = $limparTexto($_POST['fontPeca'] ?? '2');
        $dataX  = (int)($_POST['dataX']  ?? 14);  $dataY  = (int)($_POST['dataY']  ?? 92);  $fontData = $limparTexto($_POST['fontData'] ?? '2');

        $bmpX    = (int)($_POST['bmpX']    ?? 280);
        $bmpY    = (int)($_POST['bmpY']    ?? 24);
        $bmpW    = (int)($_POST['bmpW']    ?? $logo_w);
        $bmpH    = (int)($_POST['bmpH']    ?? $logo_h);
        $bmpMode = (int)($_POST['bmpMode'] ?? 0);

        $barX      = (int)($_POST['barX']      ?? 14);
        $barY      = (int)($_POST['barY']      ?? 126);
        $barType   = $limparTexto($_POST['barType'] ?? 'EAN13');
        $barH      = max(20, min(200, (int)($_POST['barH'] ?? 60)));
        $barRead   = (int)($_POST['barRead']   ?? 1);
        $barRot    = (int)($_POST['barNarrow'] ?? 0);
        $barNarrow = max(1, (int)($_POST['barWide']  ?? 2));
        $barWide   = ($barType === 'EAN13') ? $barNarrow
                                            : max(1, (int)($_POST['barWide2'] ?? 2));

        $copies = max(1, min(50, (int)($_POST['copies'] ?? 1)));

        $header  = "SIZE {$sizeW} mm, {$alturaReal} mm\r\n";
        $header .= "GAP {$gapMm} mm, {$gapOffset} mm\r\n";
        $header .= "DIRECTION {$direction}\r\n";
        $header .= "SPEED 2\r\n";
        $header .= "DENSITY 10\r\n";
        $header .= "CLS\r\n";
        $header .= "TEXT {$empX},{$empY},\"{$fontEmp}\",0,1,1,\"{$emp}\"\r\n";
        $header .= "TEXT {$modX},{$modY},\"{$fontMod}\",0,1,1,\"{$mod}\"\r\n";
        $header .= "TEXT {$pecaX},{$pecaY},\"{$fontPeca}\",0,1,1,\"{$peca}\"\r\n";
        $header .= "TEXT {$dataX},{$dataY},\"{$fontData}\",0,1,1,\"{$data}\"\r\n";

        $bitmapBin = '';
        if ($comLogo) {
            $bytesList = null;
            if (!empty($_POST['bitmapCustom']) || !empty($_POST['bitmapCustomB64'])) {
                $useW = max(1, (int)($_POST['bitmapCustomW'] ?? $bmpW));
                $useH = max(1, (int)($_POST['bitmapCustomH'] ?? $bmpH));
                $parsed = $parseBitmapInput($_POST['bitmapCustom'] ?? '', $_POST['bitmapCustomB64'] ?? '');
                if ($parsed === false) {
                    echo json_encode(['status' => 'erro', 'msg' => 'Bitmap customizado inválido.']);
                    exit;
                }
                $bytesList = $parsed;
            } elseif (!empty($logo_empresa)) {
                $useW = max(1, $bmpW);
                $useH = max(1, $bmpH);
                $bytesList = $logo_empresa;
            }

            if ($bytesList !== null) {
                $maxBytesW = max(1, (int)floor(($maxDotsW - $bmpX) / 8));
                if ($useW > $maxBytesW) $useW = $maxBytesW;
                if (($bmpY + $useH) > $maxDotsH) {
                    $useH = max(1, $maxDotsH - $bmpY);
                }
                $totalBytes = $useW * $useH;
                $bytesList  = array_slice(array_pad($bytesList, $totalBytes, 0x00), 0, $totalBytes);

                $header   .= "BITMAP {$bmpX},{$bmpY},{$useW},{$useH},{$bmpMode},";
                $bitmapBin = $packBytes($bytesList) . "\r\n";
            }
        }

        $footer  = "BARCODE {$barX},{$barY},\"{$barType}\",{$barH},{$barRead},{$barRot},{$barNarrow},{$barWide},\"{$ean}\"\r\n";
        $footer .= "PRINT {$copies},1\r\n";

        $payloadBinario = $header . $bitmapBin . $footer;
    }
    elseif ($acao === 'salvar_bitmap') {
        $tokenRecebido = $_POST['csrf'] ?? '';
        $tokenSessao   = $_SESSION['csrf_bitmap'] ?? '';
        if (!$tokenSessao || !hash_equals($tokenSessao, $tokenRecebido)) {
            http_response_code(403);
            echo json_encode(['status' => 'erro', 'msg' => 'Token CSRF inválido. Recarregue a página.']);
            exit;
        }

        $w = max(1, (int)($_POST['bitmapW'] ?? 0));
        $h = max(1, (int)($_POST['bitmapH'] ?? 0));
        $hexRaw = $_POST['bitmapData'] ?? '';
        $b64Raw = $_POST['bitmapDataB64'] ?? '';

        $bytes = $parseBitmapInput($hexRaw, $b64Raw);
        if ($bytes === false || $bytes === null) {
            http_response_code(400);
            echo json_encode(['status' => 'erro', 'msg' => 'Formato de bitmap inválido.']);
            exit;
        }

        $totalEsperado = $w * $h;
        if ($totalEsperado <= 0 || count($bytes) !== $totalEsperado) {
            http_response_code(400);
            echo json_encode([
                'status' => 'erro',
                'msg'    => 'Tamanho do bitmap não bate: ' . count($bytes) . ' bytes, esperado ' . $totalEsperado . '.'
            ]);
            exit;
        }

        $linhas = [];
        for ($i = 0; $i < count($bytes); $i += 12) {
            $chunk = array_slice($bytes, $i, 12);
            $linhas[] = '  ' . implode(', ', array_map(function ($b) {
                return '0x' . strtoupper(str_pad(dechex($b), 2, '0', STR_PAD_LEFT));
            }, $chunk)) . (($i + 12) < count($bytes) ? ',' : '');
        }

        $php  = "<?php\n";
        $php .= "// ============================================================\n";
        $php .= "// bitmap_logo.php — gerado automaticamente pela Ferramenta de Bitmap\n";
        $php .= "// Data: " . date('Y-m-d H:i:s') . "\n";
        $php .= "// Tamanho: {$w} bytes/linha × {$h} linhas = " . count($bytes) . " bytes\n";
        $php .= "// ATENÇÃO: sobrescrito via interface. Backup em bitmap_logo.php.bak\n";
        $php .= "// ============================================================\n\n";
        $php .= "\$logo_w = {$w};\n";
        $php .= "\$logo_h = {$h};\n\n";
        $php .= "\$logo_empresa = [\n" . implode("\n", $linhas) . "\n];\n";

        $arquivo = __DIR__ . '/bitmap_logo.php';
        $backup  = __DIR__ . '/bitmap_logo.php.bak';

        if (file_exists($arquivo)) {
            @copy($arquivo, $backup);
        }

        if (@file_put_contents($arquivo, $php, LOCK_EX) === false) {
            http_response_code(500);
            echo json_encode(['status' => 'erro', 'msg' => 'Falha ao gravar bitmap_logo.php (permissão?).']);
            exit;
        }

        echo json_encode([
            'status' => 'ok',
            'msg'    => 'bitmap_logo.php atualizado na raiz.',
            'w'      => $w,
            'h'      => $h,
            'bytes'  => count($bytes)
        ]);
        exit;
    }
    elseif ($acao === 'restaurar_bitmap') {
        $tokenRecebido = $_POST['csrf'] ?? '';
        $tokenSessao   = $_SESSION['csrf_bitmap'] ?? '';
        if (!$tokenSessao || !hash_equals($tokenSessao, $tokenRecebido)) {
            http_response_code(403);
            echo json_encode(['status' => 'erro', 'msg' => 'Token CSRF inválido.']);
            exit;
        }

        $arquivo = __DIR__ . '/bitmap_logo.php';
        $backup  = __DIR__ . '/bitmap_logo.php.bak';

        if (!file_exists($backup)) {
            http_response_code(404);
            echo json_encode(['status' => 'erro', 'msg' => 'Backup não encontrado (bitmap_logo.php.bak).']);
            exit;
        }

        if (!@copy($backup, $arquivo)) {
            http_response_code(500);
            echo json_encode(['status' => 'erro', 'msg' => 'Falha ao restaurar (permissão?).']);
            exit;
        }

        echo json_encode(['status' => 'ok', 'msg' => 'Backup restaurado em bitmap_logo.php.']);
        exit;
    }
    else {
        http_response_code(400);
        echo json_encode(['status' => 'erro', 'msg' => 'Ação desconhecida: ' . $acao]);
        exit;
    }

    echo json_encode([
        'status' => 'ok',
        'base64' => base64_encode($payloadBinario),
        'bytes'  => strlen($payloadBinario),
        'ean'    => $acao === 'imprimir' ? $ean : null
    ]);
    exit;
}
?>
<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <meta name="mobile-web-app-capable" content="yes">
    <meta name="apple-mobile-web-app-capable" content="yes">
    <meta name="theme-color" content="#121212">
    <title>Impressora Goldensky TSPL</title>
    <style>
        :root {
            --bg: #121212;
            --card: #1e1e1e;
            --border: #333;
            --text: #f0f0f0;
            --muted: #aaa;
            --primary: #0288d1;
            --primary-light: #4fc3f7;
            --success: #2e7d32;
            --success-light: #81c784;
            --danger: #ef5350;
            --warning: #ffb74d;
            --info: #4fc3f7;
            --input-bg: #2a2a2a;
            --input-border: #444;
        }

        * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }

        body {
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', system-ui, sans-serif;
            background: var(--bg);
            color: var(--text);
            padding: 12px;
            max-width: 480px;
            margin: auto;
            min-height: 100vh;
            -webkit-font-smoothing: antialiased;
        }

        .card {
            background: var(--card);
            padding: 14px;
            border-radius: 14px;
            margin-bottom: 12px;
            border: 1px solid var(--border);
        }

        h2 {
            margin: 0 0 10px;
            font-size: 1rem;
            color: var(--primary-light);
            display: flex;
            align-items: center;
            gap: 8px;
            font-weight: 600;
        }

        h2 .icon { font-size: 1.2rem; }

        label {
            display: block;
            font-size: 0.75rem;
            margin-top: 10px;
            color: var(--muted);
            font-weight: 500;
            text-transform: uppercase;
            letter-spacing: 0.5px;
        }

        input[type="text"], select {
            width: 100%;
            padding: 11px 12px;
            margin-top: 4px;
            border-radius: 8px;
            border: 1px solid var(--input-border);
            background: var(--input-bg);
            color: #fff;
            font-size: 0.95rem;
            transition: border-color 0.2s;
        }

        input[type="text"]:focus, select:focus {
            outline: none;
            border-color: var(--primary-light);
        }

        .input-contador {
            font-size: 0.7rem;
            color: var(--muted);
            margin-top: 3px;
            text-align: right;
            transition: color 0.2s;
        }
        .input-contador.ok { color: var(--success-light); }
        .input-contador.alerta { color: var(--warning); }
        .input-contador.cheio { color: var(--danger); }
        .input-wrap-ean { position: relative; }
        .input-wrap-ean input.cheio { border-color: var(--danger); }

        input[type="range"] {
            width: 100%;
            margin-top: 8px;
            accent-color: var(--primary-light);
        }
        input[type="color"] {
            width: 100%;
            height: 40px;
            padding: 4px;
            border-radius: 8px;
            border: 1px solid var(--input-border);
            background: var(--input-bg);
            cursor: pointer;
            margin-top: 4px;
        }

        .row-check {
            display: flex;
            align-items: center;
            gap: 8px;
            margin-top: 14px;
            padding: 8px;
            background: rgba(79,195,247,0.08);
            border-radius: 8px;
        }

        .row-check input[type="checkbox"] {
            width: 20px;
            height: 20px;
            accent-color: var(--primary-light);
            flex-shrink: 0;
        }

        .row-check label {
            margin: 0;
            color: #fff;
            font-size: 0.85rem;
            text-transform: none;
            letter-spacing: 0;
        }

        button {
            width: 100%;
            padding: 12px;
            margin-top: 8px;
            border: none;
            border-radius: 10px;
            font-weight: 600;
            font-size: 0.95rem;
            cursor: pointer;
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
            transition: transform 0.1s, opacity 0.2s;
            min-height: 48px;
        }

        button:active { transform: scale(0.97); }
        button:disabled { opacity: 0.4; cursor: not-allowed; }
        button .icon { font-size: 1.15rem; }

        .btn-bt { background: var(--primary); color: white; }
        .btn-print { background: var(--success); color: white; min-height: 54px; font-size: 1.05rem; }
        .btn-sec { background: #37474f; color: white; font-size: 0.85rem; min-height: 44px; }
        .btn-danger { background: #b71c1c; color: white; font-size: 0.85rem; min-height: 44px; }

        .grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
        .grid-3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 8px; }

        #status {
            font-size: 0.82rem;
            padding: 10px 12px;
            border-radius: 8px;
            background: #262626;
            margin-top: 10px;
            color: var(--warning);
            word-break: break-word;
            border-left: 3px solid var(--warning);
            display: flex;
            align-items: flex-start;
            gap: 8px;
        }

        #status .icon { font-size: 1rem; flex-shrink: 0; }
        #status.ok { color: var(--success-light); border-left-color: var(--success-light); }
        #status.err { color: var(--danger); border-left-color: var(--danger); }
        #status.info { color: var(--info); border-left-color: var(--info); }

        .fila-box {
            margin-top: 10px;
            padding: 10px;
            border-radius: 10px;
            background: rgba(255,255,255,0.03);
            border: 1px solid var(--border);
        }

        .fila-progresso {
            font-size: 0.78rem;
            color: var(--info);
            margin-top: 6px;
            display: none;
        }

        .aviso {
            background: #3e2723;
            border: 1px solid #ff8a65;
            color: #ffccbc;
            padding: 10px 12px;
            border-radius: 10px;
            font-size: 0.78rem;
            margin-top: 10px;
            line-height: 1.5;
        }

        .aviso ol { margin: 6px 0 0; padding-left: 18px; }
        .aviso li { margin-bottom: 3px; }

        #listaPortas { margin-top: 10px; display: flex; flex-direction: column; gap: 8px; }

        .porta-item {
            background: #263238;
            border: 1px solid var(--primary-light);
            border-radius: 10px;
            padding: 12px;
            font-size: 0.88rem;
            cursor: pointer;
            display: flex;
            align-items: center;
            gap: 10px;
            transition: background 0.15s, transform 0.1s;
            position: relative;
        }

        .porta-item:active { transform: scale(0.98); }
        .porta-item:hover { background: #37474f; }
        .porta-item.conectada { border-color: var(--success-light); background: #1b3a1e; }

        .porta-item .p-icon { font-size: 1.4rem; flex-shrink: 0; }
        .porta-item .p-body { flex: 1; min-width: 0; }
        .porta-item .p-title { font-weight: 600; color: #fff; }
        .porta-item .p-info {
            color: #b0bec5;
            font-size: 0.72rem;
            margin-top: 2px;
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
        }

        .porta-item.add { border-color: #546e7a; border-style: dashed; background: transparent; }
        .porta-item.add .p-icon { color: #90a4ae; }

        .porta-item .p-edit {
            background: transparent;
            border: none;
            color: #90a4ae;
            font-size: 1.1rem;
            width: 36px;
            height: 36px;
            min-height: 36px;
            padding: 0;
            margin: 0;
            border-radius: 50%;
            cursor: pointer;
            flex-shrink: 0;
            display: flex;
            align-items: center;
            justify-content: center;
        }

        .porta-item .p-edit:active { background: rgba(255,255,255,0.1); }

        .config-toggle {
            background: #37474f;
            color: white;
            font-size: 0.85rem;
            min-height: 44px;
            margin-top: 0;
        }

        .config-body {
            display: none;
            margin-top: 10px;
            padding-top: 10px;
            border-top: 1px solid var(--border);
        }

        .config-body.aberto { display: block; }

        .config-section-title {
            font-size: 0.75rem;
            color: var(--primary-light);
            margin-top: 14px;
            margin-bottom: 4px;
            font-weight: 600;
            text-transform: uppercase;
            letter-spacing: 0.5px;
        }

        .config-hint {
            font-size: 0.72rem;
            color: var(--muted);
            margin-top: 4px;
            line-height: 1.4;
        }

        #previewWrap {
            background: #fff;
            border-radius: 10px;
            padding: 10px;
            margin-top: 10px;
            display: flex;
            justify-content: center;
            overflow: auto;
        }
        #previewCanvas {
            max-width: 100%;
            height: auto;
            image-rendering: pixelated;
            border: 1px dashed #999;
            background: #fff;
        }
        .preview-info {
            font-size: 0.72rem;
            color: var(--muted);
            margin-top: 6px;
            text-align: center;
        }
        .preview-legend {
            display: flex;
            flex-wrap: wrap;
            gap: 10px;
            justify-content: center;
            margin-top: 8px;
            font-size: 0.7rem;
            color: #b0bec5;
        }
        .preview-legend span::before {
            content: '';
            display: inline-block;
            width: 10px; height: 10px;
            border-radius: 2px;
            margin-right: 4px;
            vertical-align: middle;
        }
        .legend-emp::before  { background: rgba(2,136,209,0.6); }
        .legend-mod::before  { background: rgba(46,125,50,0.6); }
        .legend-peca::before { background: rgba(255,183,77,0.8); }
        .legend-data::before { background: rgba(171,71,188,0.6); }
        .legend-bmp::before  { background: rgba(0,0,0,0.4); }
        .legend-bar::before  { background: rgba(239,83,80,0.7); }

        #bmpDrop {
            border: 2px dashed #4fc3f7;
            border-radius: 10px;
            padding: 20px;
            text-align: center;
            cursor: pointer;
            transition: background 0.2s;
            background: rgba(79,195,247,0.05);
            margin-top: 10px;
        }
        #bmpDrop:hover, #bmpDrop.over { background: rgba(79,195,247,0.15); }
        #bmpDrop .icon { font-size: 2rem; display: block; margin-bottom: 6px; }
        #bmpDrop .hint { font-size: 0.78rem; color: var(--muted); }
        #bmpFile { display: none; }
        #bmpOriginal, #bmpSemFundo, #bmpResultado {
            max-width: 100%;
            image-rendering: pixelated;
            border: 1px solid #444;
            border-radius: 6px;
            display: block;
            margin: 8px auto;
        }
        #bmpOriginal { max-height: 180px; background: #fff; }
        #bmpSemFundo {
            max-height: 180px;
            background:
                linear-gradient(45deg, #ccc 25%, transparent 25%),
                linear-gradient(-45deg, #ccc 25%, transparent 25%),
                linear-gradient(45deg, transparent 75%, #ccc 75%),
                linear-gradient(-45deg, transparent 75%, #ccc 75%);
            background-size: 12px 12px;
            background-position: 0 0, 0 6px, 6px -6px, -6px 0;
            background-color: #fff;
        }
        #bmpResultado { max-height: 200px; background: #fff; }
        .bmp-row { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 8px; }
        .bmp-row > div { flex: 1; min-width: 120px; }
        .bmp-actions { display: flex; gap: 6px; flex-wrap: wrap; margin-top: 10px; }
        .bmp-actions button { flex: 1; min-width: 100px; }
        .bmp-textarea {
            width: 100%;
            min-height: 120px;
            background: #0d1117;
            color: #c9d1d9;
            font-family: 'Consolas', 'Monaco', monospace;
            font-size: 0.72rem;
            border: 1px solid #30363d;
            border-radius: 8px;
            padding: 10px;
            margin-top: 8px;
            resize: vertical;
            white-space: pre;
            overflow: auto;
        }
        .bmp-info {
            font-size: 0.72rem;
            color: var(--muted);
            margin-top: 6px;
            text-align: center;
            line-height: 1.4;
        }

        .mobile-only { display: none; }
        .desktop-only { display: block; }

        body.is-android .desktop-only { display: none !important; }
        body.is-android .mobile-only  { display: flex !important; }

        body.is-android {
            padding: 8px;
            padding-bottom: env(safe-area-inset-bottom, 8px);
        }
        body.is-android .card { padding: 12px; border-radius: 12px; margin-bottom: 10px; }
        body.is-android h2 { font-size: 0.92rem; margin-bottom: 8px; }
        body.is-android h2 .icon { font-size: 1.1rem; }
        body.is-android button { padding: 10px 12px; font-size: 0.85rem; min-height: 50px; gap: 6px; }
        body.is-android button .icon { font-size: 1.4rem; }
        body.is-android .btn-print { min-height: 58px; font-size: 1rem; flex-direction: column; gap: 2px; }
        body.is-android .btn-print .icon { font-size: 1.6rem; }
        body.is-android .btn-print .label-main { font-size: 0.95rem; }
        body.is-android .btn-print .label-sub { font-size: 0.68rem; opacity: 0.8; font-weight: 400; }
        body.is-android .btn-sec { min-height: 46px; font-size: 0.78rem; flex-direction: column; gap: 2px; padding: 8px; }
        body.is-android .btn-sec .icon { font-size: 1.2rem; }
        body.is-android .btn-bt { min-height: 54px; font-size: 0.92rem; }
        body.is-android .btn-bt .icon { font-size: 1.5rem; }
        body.is-android label { font-size: 0.7rem; margin-top: 8px; }
        body.is-android input[type="text"],
        body.is-android select { padding: 12px; font-size: 1rem; border-radius: 10px; }
        body.is-android #status { font-size: 0.78rem; padding: 9px 10px; }
        body.is-android .aviso { font-size: 0.72rem; padding: 9px 10px; }
        body.is-android .porta-item { padding: 14px 12px; min-height: 56px; }
        body.is-android .porta-item .p-icon { font-size: 1.6rem; }
        body.is-android .porta-item .p-title { font-size: 0.9rem; }
        body.is-android .porta-item .p-info { font-size: 0.7rem; }
        body.is-android .porta-item .p-edit { width: 40px; height: 40px; min-height: 40px; font-size: 1.2rem; }

        @media (max-width: 480px) and (pointer: coarse) {
            body:not(.is-android) {
                padding: 8px;
                padding-bottom: env(safe-area-inset-bottom, 8px);
            }
            body:not(.is-android) .card { padding: 12px; border-radius: 12px; margin-bottom: 10px; }
            body:not(.is-android) h2 { font-size: 0.92rem; margin-bottom: 8px; }
        }

        @media (max-width: 360px) {
            button { font-size: 0.8rem; min-height: 46px; }
            .btn-print { min-height: 54px; }
            .grid-2, .grid-3 { gap: 6px; }
        }

        @keyframes pulse-bt {
            0%, 100% { box-shadow: 0 0 0 0 rgba(2,136,209,0.5); }
            50% { box-shadow: 0 0 0 8px rgba(2,136,209,0); }
        }

        .btn-bt.pulse { animation: pulse-bt 2s infinite; }
    </style>
</head>
<body>

    <div class="card">
        <h2><span class="icon">📶</span> <span class="desktop-only" style="display:inline">Bluetooth / Impressora</span><span class="mobile-only" style="display:none">Conexão</span></h2>

        <div class="aviso desktop-only">
            ⚠️ <strong>Ordem correta:</strong>
            <ol>
                <li>Ligue o Bluetooth do celular</li>
                <li>Pareie a Goldensky_BT nas configurações do Android</li>
                <li><strong>Abra o Chrome</strong> (se já estava aberto, feche completamente e reabra)</li>
                <li>Clique em "Buscar Portas Pareadas"</li>
            </ol>
        </div>

        <div class="aviso mobile-only" style="display:none; flex-direction:column; gap:6px;">
            <div style="display:flex; align-items:center; gap:6px;">
                <span style="font-size:1.1rem;">⚠️</span>
                <strong style="font-size:0.8rem;">Antes de conectar:</strong>
            </div>
            <div style="display:flex; align-items:center; gap:8px; font-size:0.75rem;"><span>📱</span> <span>Bluetooth ligado</span></div>
            <div style="display:flex; align-items:center; gap:8px; font-size:0.75rem;"><span>🔗</span> <span>Impressora pareada no Android</span></div>
            <div style="display:flex; align-items:center; gap:8px; font-size:0.75rem;"><span>🔄</span> <span>Chrome reaberto com BT já ligado</span></div>
        </div>

        <button class="btn-bt desktop-only pulse" id="btnBuscar" onclick="buscarPortas()" style="display:flex">
            <span class="icon">🔍</span> Buscar Portas Pareadas
        </button>
        <button class="btn-bt mobile-only pulse" id="btnBuscarMobile" onclick="buscarPortas()" style="display:none">
            <span class="icon">🔍</span><span>Buscar Portas</span>
        </button>

        <button class="btn-danger" id="btnDesconectar" onclick="desconectarPorta()" style="display:none">
            <span class="icon">🔌</span>
            <span class="desktop-only" style="display:inline">Desconectar Impressora</span>
            <span class="mobile-only" style="display:none">Desconectar</span>
        </button>

        <button class="btn-sec desktop-only" onclick="limparAutorizacoes()" style="display:flex">
            <span class="icon">🗑️</span> Limpar Autorizações Salvas
        </button>
        <button class="btn-danger mobile-only" onclick="limparAutorizacoes()" style="display:none">
            <span class="icon">🗑️</span><span>Limpar Permissões</span>
        </button>

        <div id="listaPortas"></div>
        <div id="status"><span class="icon">ℹ️</span><span>Status: Toque em "Buscar Portas" para listar dispositivos.</span></div>
    </div>

    <div class="card">
        <h2><span class="icon">🏷️</span> Dados da Etiqueta</h2>

        <label for="empresa">Empresa</label>
        <input type="text" id="empresa" value="Drabatec Service Assistencia">

        <label for="modelo">Modelo</label>
        <input type="text" id="modelo" value="Fab:LG">

        <label for="peca">Peça</label>
        <input type="text" id="peca" value="Mod:WD5245RA">

        <label for="data">Data</label>
        <input type="text" id="data" value="Data:<?= date('d.m.Y') ?>">

        <label for="ean">Código de Barras <span style="color:var(--muted); font-weight:400; text-transform:none; letter-spacing:0;">(12 ou 13 dígitos)</span></label>
        <div class="input-wrap-ean">
            <input type="text"
                   id="ean"
                   value="9767809879602"
                   inputmode="numeric"
                   maxlength="13"
                   pattern="[0-9]*"
                   placeholder="Ex: 9767809879602"
                   autocomplete="off"
                   oninput="limparEAN(this)">
        </div>
        <div class="input-contador" id="eanContador">13 / 13 dígitos</div>

        <div class="row-check">
            <input type="checkbox" id="comLogo" checked>
            <label for="comLogo"><span class="icon" style="font-size:1rem;">🖼️</span> Imprimir logotipo</label>
        </div>

        <div class="fila-box">
            <label for="qtdFila" style="margin-top:0;">Quantidade de etiquetas na fila (1–500)</label>
            <input type="text"
                   id="qtdFila"
                   value="1"
                   inputmode="numeric"
                   maxlength="3"
                   pattern="[0-9]*"
                   oninput="limparQtdFila(this)">
            <div class="config-hint">
                Envia 1 etiqueta por ciclo com pausa de <strong>200 ms</strong> e checagem do status da impressora antes da próxima para evitar travamentos em lotes grandes.
            </div>
            <div class="fila-progresso" id="filaProgresso"></div>
            <button class="btn-danger" id="btnCancelarFila" onclick="cancelarFilaImpressao()" style="display:none;">
                <span class="icon">⏹️</span> Cancelar Fila de Impressão
            </button>
        </div>

        <button class="btn-print desktop-only" id="btnImprimirDesktop" onclick="executarAcao('imprimir')" style="display:flex">
            <span class="icon">🖨️</span> Imprimir Etiqueta
        </button>
        <button class="btn-print mobile-only" id="btnImprimirMobile" onclick="executarAcao('imprimir')" style="display:none">
            <span class="icon">🖨️</span>
            <span class="label-main">Imprimir</span>
            <span class="label-sub">Fila + 200ms</span>
        </button>

        <div class="grid-2 desktop-only" style="display:grid">
            <button class="btn-sec" onclick="executarAcao('calibrar')"><span class="icon">📏</span> Calibrar Gap</button>
            <button class="btn-sec" onclick="executarAcao('ajustar')"><span class="icon">⚙️</span> Ajustes</button>
        </div>
        <div class="grid-2 mobile-only" style="display:none">
            <button class="btn-sec" onclick="executarAcao('calibrar')"><span class="icon">📏</span><span>Calibrar</span></button>
            <button class="btn-sec" onclick="executarAcao('ajustar')"><span class="icon">⚙️</span><span>Ajustes</span></button>
        </div>
    </div>

    <div class="card">
        <h2><span class="icon">👁️</span> Pré-visualização</h2>
        <div id="previewWrap">
            <canvas id="previewCanvas" width="500" height="400"></canvas>
        </div>
        <div class="preview-info" id="previewInfo">—</div>
        <div id="bmpAtivoAviso" style="display:none; font-size:0.72rem; color:var(--success-light); text-align:center; margin-top:4px;">
            ✅ Bitmap personalizado ativo — será usado na impressão
        </div>
        <div class="preview-legend">
            <span class="legend-emp">Empresa</span>
            <span class="legend-mod">Modelo</span>
            <span class="legend-peca">Peça</span>
            <span class="legend-data">Data</span>
            <span class="legend-bmp">Logo</span>
            <span class="legend-bar">Barcode</span>
        </div>
    </div>

    <div class="card">
        <h2><span class="icon">🖼️</span> Ferramenta de Bitmap TSPL</h2>
        <div class="config-hint">
            Converta imagens de alta resolução (PNG/JPG/WEBP) para o formato <strong>BITMAP</strong> da impressora com remoção de fundo e redução gradual anti-serrilhado.
            Padrão: <strong>128×128 dots</strong> (16 bytes × 128 linhas).
        </div>

        <div id="bmpDrop" onclick="document.getElementById('bmpFile').click()">
            <span class="icon">📤</span>
            <div><strong>Toque para escolher</strong> ou arraste uma imagem (alta resolução)</div>
            <div class="hint">PNG, JPG, GIF, WEBP · até 15 MB · ou cole com Ctrl+V</div>
        </div>
        <input type="file" id="bmpFile" accept="image/*">

        <div class="bmp-row">
            <div>
                <label for="bmpTargetW">Largura (dots)</label>
                <input type="text" id="bmpTargetW" value="128" inputmode="numeric">
            </div>
            <div>
                <label for="bmpTargetH">Altura (dots)</label>
                <input type="text" id="bmpTargetH" value="128" inputmode="numeric">
            </div>
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpCorteMargem">
            <label for="bmpCorteMargem"><span class="icon" style="font-size:1rem;">📐</span> Cortar bordas vazias/brancas antes de reduzir</label>
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpDownsampleGradual" checked>
            <label for="bmpDownsampleGradual"><span class="icon" style="font-size:1rem;">📉</span> Redução gradual (melhor em fotos/alta resolução)</label>
        </div>

        <label for="bmpQualidade">Modo de qualidade</label>
        <select id="bmpQualidade">
            <option value="auto" selected>Auto (detecta o tipo)</option>
            <option value="logo">Logo / ícone (mais nítido)</option>
            <option value="texto">Texto pequeno (melhor legibilidade)</option>
            <option value="foto">Foto / gradiente</option>
        </select>
        <div class="config-hint" id="bmpQualidadeHint">
            <strong>Auto:</strong> detecta se a imagem tem poucas cores (logo/texto) ou muitas (foto) e escolhe o melhor pipeline.
        </div>

        <div class="config-section-title">🧹 Remoção de fundo</div>
        <label for="bmpRemoverFundo">Modo</label>
        <select id="bmpRemoverFundo">
            <option value="nenhum" selected>Nenhum (manter fundo)</option>
            <option value="cantos">Cantos (flood-fill a partir das bordas)</option>
            <option value="cor">Cor específica</option>
            <option value="claro">Fundo claro (remove branco/cinza claro)</option>
            <option value="escuro">Fundo escuro (remove preto/cinza escuro)</option>
        </select>
        <div class="config-hint" id="bmpFundoHint">
            <strong>Nenhum:</strong> mantém o fundo original da imagem.
        </div>

        <div class="bmp-row" id="bmpCorFundoRow" style="display:none;">
            <div>
                <label for="bmpCorFundo">Cor a remover</label>
                <input type="color" id="bmpCorFundo" value="#ffffff">
            </div>
            <div>
                <label for="bmpToleranciaFundo">Tolerância (<span id="bmpToleranciaValor">45</span>)</label>
                <input type="range" id="bmpToleranciaFundo" min="0" max="255" value="45">
            </div>
        </div>

        <div id="bmpToleranciaRow">
            <label for="bmpToleranciaGlobal">Tolerância global (<span id="bmpToleranciaGlobalValor">45</span>)</label>
            <input type="range" id="bmpToleranciaGlobal" min="0" max="255" value="45">
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpSuavizarBorda" checked>
            <label for="bmpSuavizarBorda"><span class="icon" style="font-size:1rem;">✂️</span> Suavizar borda (anti-serrilhado)</label>
        </div>

        <div class="bmp-row">
            <div>
                <label for="bmpThreshold">Limiar (0–255)</label>
                <input type="text" id="bmpThreshold" value="128" inputmode="numeric">
            </div>
            <div>
                <label for="bmpDither">Dithering</label>
                <select id="bmpDither">
                    <option value="none">Nenhum (mais nítido)</option>
                    <option value="floyd" selected>Floyd-Steinberg (fotos)</option>
                    <option value="bayer">Bayer 4×4 (textos)</option>
                </select>
            </div>
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpAutoContraste" checked>
            <label for="bmpAutoContraste"><span class="icon" style="font-size:1rem;">🎚️</span> Auto-contraste (recomendado)</label>
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpNitidez" checked>
            <label for="bmpNitidez"><span class="icon" style="font-size:1rem;">🔎</span> Realce de bordas (unsharp leve)</label>
        </div>

        <div class="row-check">
            <input type="checkbox" id="bmpInverter">
            <label for="bmpInverter"><span class="icon" style="font-size:1rem;">🔄</span> Inverter cores (preto ↔ branco)</label>
        </div>

        <button class="btn-sec" onclick="processarBitmap()">
            <span class="icon">⚙️</span> Converter Imagem
        </button>

        <div class="bmp-row">
            <div>
                <div class="bmp-info">Original</div>
                <canvas id="bmpOriginal" width="200" height="200"></canvas>
            </div>
            <div>
                <div class="bmp-info">Sem fundo</div>
                <canvas id="bmpSemFundo" width="200" height="200"></canvas>
            </div>
            <div>
                <div class="bmp-info">Bitmap TSPL (1 bit)</div>
                <canvas id="bmpResultado" width="200" height="200"></canvas>
            </div>
        </div>

        <div class="bmp-info" id="bmpStatus">Nenhuma imagem carregada.</div>

        <div class="bmp-actions">
            <button class="btn-sec" onclick="copiarArrayHex()">
                <span class="icon">📋</span> Copiar HEX
            </button>
            <button class="btn-sec" onclick="copiarComandoTSPL()">
                <span class="icon">📋</span> Copiar TSPL
            </button>
            <button class="btn-sec" onclick="copiarPHP()">
                <span class="icon">📋</span> Copiar PHP
            </button>
        </div>

        <label for="bmpHexOutput" style="margin-top:14px;">Array HEX (pronto para o PHP)</label>
        <textarea class="bmp-textarea" id="bmpHexOutput" readonly></textarea>

        <label for="bmpTsplOutput">Comando TSPL</label>
        <textarea class="bmp-textarea" id="bmpTsplOutput" readonly style="min-height:80px;"></textarea>

        <label for="bmpPhpOutput">Código PHP completo</label>
        <textarea class="bmp-textarea" id="bmpPhpOutput" readonly></textarea>

        <div class="bmp-actions">
            <button class="btn-sec" onclick="baixarArquivo('hex')">
                <span class="icon">💾</span> Baixar .txt
            </button>
            <button class="btn-sec" onclick="baixarArquivo('php')">
                <span class="icon">💾</span> Baixar .php
            </button>
        </div>

        <div class="config-hint" style="margin-top:12px;">
            <strong>Fluxo correto:</strong> ajuste visualmente até o preview ficar bom.
            Só clique em <strong>"Substituir bitmap_logo.php"</strong> quando estiver satisfeito — é aí que o servidor grava
            o <code>.bak</code> e o novo arquivo.
        </div>

        <button class="btn-bt" onclick="usarBitmapNaEtiqueta()" style="margin-top:10px;">
            <span class="icon">💾</span> Substituir bitmap_logo.php na raiz
        </button>
        <button class="btn-danger" onclick="restaurarBackupBitmap()" style="margin-top:6px;">
            <span class="icon">↩️</span> Restaurar backup (bitmap_logo.php.bak)
        </button>
    </div>

    <div class="card">
        <button class="config-toggle" onclick="toggleConfig()">
            <span class="icon">⚙️</span> <span id="configToggleLabel">Configurações Avançadas TSPL</span>
        </button>

        <div class="config-body" id="configBody">
            <div class="config-hint">
                Os valores abaixo já estão no <strong>padrão original</strong> (50×40mm, GAP 3mm, etc.). Só altere se precisar. Suas alterações ficam salvas automaticamente.
            </div>

            <div class="config-section-title">📐 Tamanho / GAP</div>
            <div class="grid-2">
                <div><label for="sizeW">Largura (mm)</label><input type="text" id="sizeW" value="50" inputmode="decimal"></div>
                <div><label for="sizeH">Altura (mm)</label><input type="text" id="sizeH" value="40" inputmode="decimal"></div>
            </div>
            <div class="grid-2">
                <div><label for="gapMm">GAP (mm)</label><input type="text" id="gapMm" value="3" inputmode="decimal"></div>
                <div><label for="gapOffset">GAP Offset (mm)</label><input type="text" id="gapOffset" value="0" inputmode="decimal"></div>
            </div>
            <label for="direction">Direction (0=normal, 1=180°)</label>
            <input type="text" id="direction" value="0" inputmode="numeric">

            <div class="config-section-title">📝 Textos — X, Y, Fonte</div>
            <label>Empresa</label>
            <div class="grid-3">
                <input type="text" id="empX" value="14" inputmode="numeric" placeholder="X">
                <input type="text" id="empY" value="12" inputmode="numeric" placeholder="Y">
                <input type="text" id="fontEmp" value="2" inputmode="numeric" placeholder="Fonte">
            </div>
            <label>Modelo</label>
            <div class="grid-3">
                <input type="text" id="modX" value="14" inputmode="numeric" placeholder="X">
                <input type="text" id="modY" value="40" inputmode="numeric" placeholder="Y">
                <input type="text" id="fontMod" value="2" inputmode="numeric" placeholder="Fonte">
            </div>
            <label>Peça</label>
            <div class="grid-3">
                <input type="text" id="pecaX" value="14" inputmode="numeric" placeholder="X">
                <input type="text" id="pecaY" value="66" inputmode="numeric" placeholder="Y">
                <input type="text" id="fontPeca" value="2" inputmode="numeric" placeholder="Fonte">
            </div>
            <label>Data</label>
            <div class="grid-3">
                <input type="text" id="dataX" value="14" inputmode="numeric" placeholder="X">
                <input type="text" id="dataY" value="92" inputmode="numeric" placeholder="Y">
                <input type="text" id="fontData" value="2" inputmode="numeric" placeholder="Fonte">
            </div>

            <div class="config-section-title">🖼️ Bitmap (logo)</div>
            <div class="grid-2">
                <div><label for="bmpX">X</label><input type="text" id="bmpX" value="280" inputmode="numeric"></div>
                <div><label for="bmpY">Y</label><input type="text" id="bmpY" value="24" inputmode="numeric"></div>
            </div>
            <div class="grid-2">
                <div><label for="bmpW">Largura (bytes)</label><input type="text" id="bmpW" value="16" inputmode="numeric"></div>
                <div><label for="bmpH">Altura (dots)</label><input type="text" id="bmpH" value="128" inputmode="numeric"></div>
            </div>
            <label for="bmpMode">Modo (0=OVERWRITE, 1=OR, 2=XOR)</label>
            <input type="text" id="bmpMode" value="0" inputmode="numeric">

            <div class="config-section-title">📊 Código de Barras</div>
            <div class="grid-2">
                <div><label for="barX">X</label><input type="text" id="barX" value="14" inputmode="numeric"></div>
                <div><label for="barY">Y</label><input type="text" id="barY" value="126" inputmode="numeric"></div>
            </div>
            <label for="barType">Tipo</label>
            <input type="text" id="barType" value="EAN13">
            <div class="grid-2">
                <div><label for="barH">Altura</label><input type="text" id="barH" value="60" inputmode="numeric"></div>
                <div><label for="barRead">Legível (0/1)</label><input type="text" id="barRead" value="1" inputmode="numeric"></div>
            </div>
            <div class="grid-3">
                <div><label for="barNarrow">Narrow (=rotation)</label><input type="text" id="barNarrow" value="0" inputmode="numeric"></div>
                <div><label for="barWide">Wide (=narrow)</label><input type="text" id="barWide" value="2" inputmode="numeric"></div>
                <div><label for="barWide2">Wide2 (não-EAN13)</label><input type="text" id="barWide2" value="2" inputmode="numeric"></div>
            </div>
            <div class="config-hint">
                Mapeamento (idêntico ao original que imprime certo): <code>barNarrow</code> vira <strong>rotação</strong>,
                <code>barWide</code> vira <strong>narrow</strong>, <code>barWide2</code> vira <strong>wide</strong> (p/ tipos ≠ EAN13).
                Para EAN13, narrow=wide=2.
            </div>

            <div class="config-section-title">🖨️ Impressão</div>
            <label for="copies">Cópias por etiqueta (TSPL)</label>
            <input type="text" id="copies" value="1" inputmode="numeric">

            <button class="btn-sec" onclick="restaurarPadroes()" style="margin-top:14px;">
                <span class="icon">↩️</span> Restaurar Padrões Originais
            </button>
        </div>
    </div>

<script>
var ENDPOINT = location.pathname || 'impressora36.php';
var CSRF_BITMAP = <?= json_encode($CSRF_BITMAP) ?>;

var PADROES = {
    sizeW: '50', sizeH: '40',
    gapMm: '3', gapOffset: '0', direction: '0',
    empX: '14', empY: '12', fontEmp: '2',
    modX: '14', modY: '40', fontMod: '2',
    pecaX: '14', pecaY: '66', fontPeca: '2',
    dataX: '14', dataY: '92', fontData: '2',
    bmpX: '280', bmpY: '24', bmpW: '16', bmpH: '128', bmpMode: '0',
    barX: '14', barY: '126', barType: 'EAN13', barH: '60',
    barRead: '1', barNarrow: '0', barWide: '2', barWide2: '2',
    copies: '1'
};

var portaSerial = null;
var writer = null;
var portasCache = [];
var logoBytes = null;
var logoW = 16, logoH = 128;

var filaAtiva = false;
var cancelarFila = false;
var DELAY_FILA_MS = 200;

var bmpOriginalImg = null;
var bmpOriginalObjectUrl = null;
var bmpTargetBytes = null;
var bmpTargetBytesPerRow = 0;
var bmpTargetH = 0;

var STORAGE_PORTAS = 'goldensky_portas_nomes';
var STORAGE_CONFIG  = 'goldensky_config_tspl';
var STORAGE_BITMAP  = 'goldensky_bitmap_ativo';
var DOTS_PER_MM = 8;
var MAX_FILE_BYTES = 15 * 1024 * 1024;
var MAX_SAFE_DIM = 6000;

function limparQtdFila(input) {
    var digits = (input.value || '').replace(/\D/g, '');
    if (digits.length > 3) digits = digits.substr(0, 3);
    if (input.value !== digits) {
        input.value = digits;
    }
}

function obterQtdFila() {
    var el = document.getElementById('qtdFila');
    var val = parseInt((el && el.value) ? el.value.replace(/\D/g, '') : '1', 10);
    if (isNaN(val) || val < 1) val = 1;
    if (val > 500) val = 500;
    if (el) el.value = String(val);
    return val;
}

function atualizarProgressoFila(texto, visivel) {
    var el = document.getElementById('filaProgresso');
    if (!el) return;
    el.textContent = texto || '';
    el.style.display = visivel ? 'block' : 'none';
}

function alternarEstadoFila(emExecucao) {
    filaAtiva = emExecucao;
    var btnCancel = document.getElementById('btnCancelarFila');
    var bDesk = document.getElementById('btnImprimirDesktop');
    var bMob  = document.getElementById('btnImprimirMobile');
    var qtdEl = document.getElementById('qtdFila');
    if (btnCancel) btnCancel.style.display = emExecucao ? 'flex' : 'none';
    if (bDesk) bDesk.disabled = emExecucao;
    if (bMob)  bMob.disabled  = emExecucao;
    if (qtdEl) qtdEl.disabled = emExecucao;
}

function cancelarFilaImpressao() {
    if (!filaAtiva) return;
    cancelarFila = true;
    logStatus('Cancelando fila após o ciclo atual...', 'warn');
}

function dormirMs(ms) {
    return new Promise(function(resolve) {
        setTimeout(resolve, ms);
    });
}

async function verificarStatusImpressora(timeoutMs) {
    if (!portaSerial || !portaSerial.readable || portaSerial.readable.locked) {
        return { ok: true, statusText: 'sem leitura direta' };
    }

    var reader = null;
    try {
        // Consulta status TSPL (~!?) caso a impressora responda
        if (writer) {
            try {
                await writer.write(new TextEncoder().encode("!\r\n"));
            } catch (_) {}
        }

        reader = portaSerial.readable.getReader();
        var acumulado = '';
        var inicio = Date.now();

        while (Date.now() - inicio < timeoutMs) {
            var raceResult = await Promise.race([
                reader.read(),
                dormirMs(Math.max(20, Math.min(80, timeoutMs - (Date.now() - inicio)))).then(function() {
                    return { timeout: true };
                })
            ]);

            if (raceResult && raceResult.timeout) {
                break;
            }
            if (raceResult.done) {
                break;
            }
            if (raceResult.value && raceResult.value.length > 0) {
                acumulado += new TextDecoder().decode(raceResult.value);
                // Códigos comuns de erro TSPL/ESC: 0x04 paper out, 0x02 jam/head open
                for (var i = 0; i < raceResult.value.length; i++) {
                    var b = raceResult.value[i];
                    if (b === 0x04 || b === 0x02) {
                        return { ok: false, statusText: 'falta de papel/tampa aberta (0x0' + b.toString(16) + ')' };
                    }
                }
                if (/out of paper|paper empty|head open|jam|error/i.test(acumulado)) {
                    return { ok: false, statusText: acumulado.trim() };
                }
                if (b === 0x00 || b === 0x01 || b === 0x10) {
                    return { ok: true, statusText: 'pronta' };
                }
            }
        }
        return { ok: true, statusText: 'ok (sem erro)' };
    } catch (_) {
        return { ok: true, statusText: 'ok' };
    } finally {
        if (reader) {
            try { reader.releaseLock(); } catch (_) {}
        }
    }
}

function limparEAN(input) {
    var digits = (input.value || '').replace(/\D/g, '');
    if (digits.length > 13) digits = digits.substr(0, 13);
    if (input.value !== digits) {
        var pos = input.selectionStart;
        input.value = digits;
        try {
            var novoPos = Math.min(pos, digits.length);
            input.setSelectionRange(novoPos, novoPos);
        } catch (_) {}
    }
    atualizarContadorEAN();
    drawPreviewDebounced();
}

function atualizarContadorEAN() {
    var el = document.getElementById('ean');
    var cont = document.getElementById('eanContador');
    if (!el || !cont) return;
    var n = (el.value || '').replace(/\D/g, '').length;
    cont.textContent = n + ' / 13 dígitos';
    cont.classList.remove('ok', 'alerta', 'cheio');
    if (n === 12 || n === 13) {
        cont.classList.add('ok');
        el.classList.remove('cheio');
    } else if (n >= 10) {
        cont.classList.add('alerta');
        el.classList.remove('cheio');
    } else if (n === 0) {
        el.classList.remove('cheio');
    } else {
        cont.classList.add('cheio');
        el.classList.add('cheio');
    }
}

document.addEventListener('DOMContentLoaded', function() {
    var el = document.getElementById('ean');
    if (el) {
        var limpo = (el.value || '').replace(/\D/g, '').substr(0, 13);
        if (el.value !== limpo) el.value = limpo;
    }
    atualizarContadorEAN();
});

function carregarNomes() {
    try { return JSON.parse(localStorage.getItem(STORAGE_PORTAS) || '{}'); }
    catch (_) { return {}; }
}
function chavePorta(porta, idx) {
    var info = porta.getInfo ? porta.getInfo() : {};
    if (info.usbVendorId) return 'usb_' + info.usbVendorId + '_' + info.usbProductId;
    var i = (idx !== undefined) ? idx : portasCache.indexOf(porta);
    return 'bt_' + (i >= 0 ? i : 'unknown');
}
function salvarNome(porta, nome, idx) {
    var nomes = carregarNomes();
    nomes[chavePorta(porta, idx)] = nome;
    localStorage.setItem(STORAGE_PORTAS, JSON.stringify(nomes));
}
function obterNome(porta, idx) {
    return carregarNomes()[chavePorta(porta, idx)] || null;
}

function salvarConfig() {
    var cfg = {};
    Object.keys(PADROES).forEach(function(id) {
        var el = document.getElementById(id);
        if (el) cfg[id] = el.value;
    });
    try { localStorage.setItem(STORAGE_CONFIG, JSON.stringify(cfg)); } catch (e) {}
}

function carregarConfig() {
    try {
        var cfg = JSON.parse(localStorage.getItem(STORAGE_CONFIG) || '{}');
        Object.keys(PADROES).forEach(function(id) {
            var el = document.getElementById(id);
            if (el && cfg[id] !== undefined) el.value = cfg[id];
        });
    } catch (_) {}
}

function restaurarPadroes() {
    Object.keys(PADROES).forEach(function(id) {
        var el = document.getElementById(id);
        if (el) el.value = PADROES[id];
    });
    salvarConfig();
    drawPreview();
    logStatus('Configurações restauradas ao padrão original.', 'ok');
}

function toggleConfig() {
    var body = document.getElementById('configBody');
    var label = document.getElementById('configToggleLabel');
    body.classList.toggle('aberto');
    label.textContent = body.classList.contains('aberto')
        ? 'Fechar Configurações'
        : 'Configurações Avançadas TSPL';
}

function logStatus(msg, tipo) {
    if (tipo === undefined) tipo = 'warn';
    var el = document.getElementById('status');
    el.classList.remove('ok', 'err', 'info');
    if (tipo === 'ok')   el.classList.add('ok');
    if (tipo === 'err')  el.classList.add('err');
    if (tipo === 'info') el.classList.add('info');
    var iconMap = { ok: '✅', err: '❌', info: 'ℹ️', warn: '⚠️' };
    el.innerHTML = '<span class="icon">' + (iconMap[tipo] || 'ℹ️') + '</span><span>' + msg + '</span>';
}

function atualizarUIEstado(conectado) {
    var btnDesc = document.getElementById('btnDesconectar');
    var btnBuscar = document.getElementById('btnBuscar');
    var btnBuscarMobile = document.getElementById('btnBuscarMobile');
    var isAndroid = document.body.classList.contains('is-android');

    if (conectado) {
        if (btnDesc) btnDesc.style.display = 'flex';
        if (btnBuscar) btnBuscar.style.display = 'none';
        if (btnBuscarMobile) btnBuscarMobile.style.display = 'none';
    } else {
        if (btnDesc) btnDesc.style.display = 'none';
        if (btnBuscar) btnBuscar.style.display = isAndroid ? 'none' : 'flex';
        if (btnBuscarMobile) btnBuscarMobile.style.display = isAndroid ? 'flex' : 'none';
    }
}

function verificarSuporte() {
    if (!('serial' in navigator)) {
        throw new Error('Web Serial API não suportada. Use Chrome no Android (HTTPS).');
    }
}

async function carregarLogo() {
    try {
        var f = new FormData();
        f.append('acao', 'logo');
        var res = await fetch(ENDPOINT, { method: 'POST', body: f });
        var json = await res.json();
        if (json.status === 'ok' && json.logo) {
            var bin = atob(json.logo);
            logoBytes = new Uint8Array(bin.length);
            for (var i = 0; i < bin.length; i++) logoBytes[i] = bin.charCodeAt(i);
            logoW = json.w || 16;
            logoH = json.h || 128;
            drawPreview();
        }
    } catch (e) {
        console.warn('Não foi possível carregar o logo:', e);
    }
}

var EAN_L = ['0001101','0011001','0010011','0111101','0100011','0110001','0101111','0111011','0110111','0001011'];
var EAN_G = ['0100111','0110011','0011011','0100001','0011101','0111001','0000101','0010001','0001001','0010111'];
var EAN_R = ['1110010','1100110','1101100','1000010','1011100','1001110','1010000','1000100','1001000','1110100'];
var EAN_PARITY = ['LLLLLL','LLGLGG','LLGGLG','LLGGGL','LGLLGG','LGGLLG','LGGGLL','LGLGLG','LGLGGL','LGGLGL'];

function calcularDigitoEAN13(digitos) {
    var soma = 0;
    for (var i = 0; i < 12; i++) {
        soma += parseInt(digitos[i]) * (i % 2 === 0 ? 1 : 3);
    }
    return (10 - (soma % 10)) % 10;
}

function prepararEAN12(codigo) {
    var raw = (codigo || '').replace(/\D/g, '');
    if (raw.length > 13) raw = raw.substr(0, 13);
    if (!raw) return { digits: '', status: 'vazio', msg: 'Sem código' };
    if (raw.length === 13) {
        var esperado = calcularDigitoEAN13(raw.substr(0, 12));
        if (parseInt(raw[12]) !== esperado) {
            return { digits: raw.substr(0, 12), status: 'invalido',
                     msg: 'EAN-13 inválido (verificador deveria ser ' + esperado + ')' };
        }
        return { digits: raw.substr(0, 12), status: 'ok', msg: 'EAN-13 válido' };
    }
    if (raw.length === 12) {
        return { digits: raw, status: 'ok', msg: 'EAN-13 válido (12 dígitos)' };
    }
    return { digits: raw, status: 'generico',
             msg: 'Código genérico (' + raw.length + ' dígitos, não padronizado)' };
}

function bitsEAN13(digits12) {
    var dig13 = digits12 + calcularDigitoEAN13(digits12);
    var primeiro = parseInt(dig13[0]);
    var paridade = EAN_PARITY[primeiro];
    var bits = '101';
    for (var i = 0; i < 6; i++) {
        var d = parseInt(dig13[i + 1]);
        bits += paridade[i] === 'L' ? EAN_L[d] : EAN_G[d];
    }
    bits += '01010';
    for (var i = 0; i < 6; i++) {
        var d = parseInt(dig13[i + 7]);
        bits += EAN_R[d];
    }
    bits += '101';
    return bits;
}

function analisarCodigoBarras(codigo) {
    var n = prepararEAN12(codigo);
    if (n.status === 'vazio') return { bits: null, digits: '', status: 'vazio', msg: n.msg };
    if (n.status === 'ok') {
        return { bits: bitsEAN13(n.digits), digits: n.digits, status: n.status, msg: n.msg };
    }
    if (n.status === 'invalido') {
        return { bits: null, digits: n.digits, status: 'invalido', msg: n.msg };
    }
    var bitsG = '';
    for (var j = 0; j < n.digits.length; j++) {
        var v = parseInt(n.digits[j], 10);
        var larguraBarra = Math.max(1, v + 1);
        bitsG += new Array(larguraBarra + 1).join('1') + '0';
    }
    bitsG = '1111' + '0' + bitsG + '0' + '1111';
    return { bits: bitsG, digits: n.digits, status: 'generico', msg: n.msg };
}

function drawBitmap(ctx, bytes, wBytes, hDots, x, y, scale) {
    if (!bytes) return;
    var wPx = wBytes * 8;

    var off = document.createElement('canvas');
    off.width = wPx;
    off.height = hDots;
    var offCtx = off.getContext('2d');
    offCtx.fillStyle = '#fff';
    offCtx.fillRect(0, 0, wPx, hDots);
    offCtx.fillStyle = '#000';
    for (var row = 0; row < hDots; row++) {
        for (var col = 0; col < wPx; col++) {
            var byteIdx = row * wBytes + Math.floor(col / 8);
            if (byteIdx >= bytes.length) break;
            var bit = 7 - (col % 8);
            if ((bytes[byteIdx] >> bit) & 1) {
                offCtx.fillRect(col, row, 1, 1);
            }
        }
    }

    var oldSmooth = ctx.imageSmoothingEnabled;
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(off, 0, 0, wPx, hDots, x, y, wPx * scale, hDots * scale);
    ctx.imageSmoothingEnabled = oldSmooth;
}

function drawPreview() {
    var canvas = document.getElementById('previewCanvas');
    if (!canvas) return;
    var ctx = canvas.getContext('2d');

    function v(id, def) {
        var el = document.getElementById(id);
        return el ? el.value : def;
    }
    var sizeW   = parseFloat(v('sizeW', 50)) || 50;
    var sizeH   = parseFloat(v('sizeH', 40)) || 40;
    var gapMm   = parseFloat(v('gapMm', 3)) || 3;
    var empText  = v('empresa', '');
    var modText  = v('modelo', '');
    var pecaText = v('peca', '');
    var dataText = v('data', '');
    var ean      = v('ean', '');
    var comLogo  = document.getElementById('comLogo') ? document.getElementById('comLogo').checked : false;

    var empX = parseFloat(v('empX', '14')) || 0;
    var empY = parseFloat(v('empY', '12')) || 0;
    var modX = parseFloat(v('modX', '14')) || 0;
    var modY = parseFloat(v('modY', '40')) || 0;
    var pecaX = parseFloat(v('pecaX', '14')) || 0;
    var pecaY = parseFloat(v('pecaY', '66')) || 0;
    var dataX = parseFloat(v('dataX', '14')) || 0;
    var dataY = parseFloat(v('dataY', '92')) || 0;

    var fontEmp  = v('fontEmp', '2');
    var fontMod  = v('fontMod', '2');
    var fontPeca = v('fontPeca', '2');
    var fontData = v('fontData', '2');

    var bmpX = parseFloat(v('bmpX', '280')) || 0;
    var bmpY = parseFloat(v('bmpY', '24')) || 0;
    var bmpW = parseFloat(v('bmpW', '16')) || 16;
    var bmpH = parseFloat(v('bmpH', '128')) || 128;

    var barX = parseFloat(v('barX', '14')) || 0;
    var barY = parseFloat(v('barY', '126')) || 0;
    var barH = parseFloat(v('barH', '60')) || 60;
    var barRead = v('barRead', '1') === '1';
    var barModule = parseFloat(v('barWide', '2')) || 2;

    var labelWdots = sizeW * DOTS_PER_MM;
    var labelHdots = sizeH * DOTS_PER_MM;
    var gapDots    = gapMm * DOTS_PER_MM;

    var margin = 20;
    var scale = Math.min(
        (canvas.width - margin * 2) / labelWdots,
        (canvas.height - margin * 2) / (labelHdots + gapDots)
    );

    ctx.fillStyle = '#f0f0f0';
    ctx.fillRect(0, 0, canvas.width, canvas.height);

    var labelPxW = labelWdots * scale;
    var labelPxH = labelHdots * scale;
    var offsetX = (canvas.width - labelPxW) / 2;
    var offsetY = (canvas.height - (labelPxH + gapDots * scale)) / 2;

    ctx.fillStyle = '#d0d0d0';
    ctx.fillRect(offsetX, offsetY + labelPxH, labelPxW, gapDots * scale);
    ctx.strokeStyle = '#999';
    ctx.setLineDash([3, 3]);
    ctx.strokeRect(offsetX, offsetY + labelPxH, labelPxW, gapDots * scale);
    ctx.setLineDash([]);

    ctx.fillStyle = '#ffffff';
    ctx.fillRect(offsetX, offsetY, labelPxW, labelPxH);
    ctx.strokeStyle = '#666';
    ctx.strokeRect(offsetX, offsetY, labelPxW, labelPxH);

    function toX(dots) { return offsetX + dots * scale; }
    function toY(dots) { return offsetY + dots * scale; }

    var fontSizes = { '1': 12, '2': 20, '3': 24, '4': 32, '5': 48 };

    function drawText(text, x, y, font, color) {
        if (!text) return;
        var fs = (fontSizes[font] || 20) * scale;
        ctx.fillStyle = color;
        ctx.font = 'bold ' + fs + 'px monospace';
        ctx.textBaseline = 'top';
        ctx.fillText(text, toX(x), toY(y), Math.max(0, labelPxW - (x * scale)));
    }

    drawText(empText,  empX,  empY,  fontEmp,  'rgba(2,136,209,0.9)');
    drawText(modText,  modX,  modY,  fontMod,  'rgba(46,125,50,0.9)');
    drawText(pecaText, pecaX, pecaY, fontPeca, 'rgba(255,152,0,0.95)');
    drawText(dataText, dataX, dataY, fontData, 'rgba(171,71,188,0.9)');

    if (comLogo) {
        var bw = bmpW * 8 * scale;
        var bh = bmpH * scale;
        ctx.strokeStyle = 'rgba(0,0,0,0.3)';
        ctx.setLineDash([1, 3]);
        ctx.strokeRect(toX(bmpX), toY(bmpY), bw, bh);
        ctx.setLineDash([]);
        if (logoBytes) {
            drawBitmap(ctx, logoBytes, bmpW, bmpH, toX(bmpX), toY(bmpY), scale);
        } else {
            ctx.fillStyle = 'rgba(0,0,0,0.5)';
            ctx.font = Math.max(9, 10 * scale) + 'px sans-serif';
            ctx.textBaseline = 'middle';
            ctx.textAlign = 'center';
            ctx.fillText('carregando...', toX(bmpX) + bw / 2, toY(bmpY) + bh / 2);
            ctx.textAlign = 'left';
        }
    }

    var analise = analisarCodigoBarras(ean);
    if (analise.bits) {
        var bits = analise.bits;
        var totalModules = bits.length;
        var moduleDots = barModule > 0 ? barModule : 2;
        var maxW = labelWdots - barX - 4;
        var barDotsW = totalModules * moduleDots;
        var moduleScale = barDotsW > maxW ? maxW / totalModules : moduleDots;

        var offH = Math.max(1, Math.round(barH));
        var off = document.createElement('canvas');
        off.width = totalModules;
        off.height = offH;
        var offCtx = off.getContext('2d');
        offCtx.fillStyle = '#fff';
        offCtx.fillRect(0, 0, totalModules, offH);
        offCtx.fillStyle = '#000';
        for (var i = 0; i < bits.length; i++) {
            if (bits[i] === '1') offCtx.fillRect(i, 0, 1, offH);
        }

        var destX = toX(barX);
        var destY = toY(barY);
        var destW = totalModules * moduleScale * scale;
        var destH = barH * scale;

        var oldSmooth = ctx.imageSmoothingEnabled;
        ctx.imageSmoothingEnabled = false;
        ctx.drawImage(off, 0, 0, totalModules, offH, destX, destY, destW, destH);
        ctx.imageSmoothingEnabled = oldSmooth;

        if (barRead) {
            var fs = Math.max(7, 8 * scale);
            ctx.fillStyle = '#000';
            ctx.font = 'bold ' + fs + 'px monospace';
            ctx.textBaseline = 'top';
            ctx.textAlign = 'center';

            if (analise.status === 'ok') {
                var d = analise.digits + calcularDigitoEAN13(analise.digits);
                var modulePxW = moduleScale * scale;
                ctx.textAlign = 'left';
                ctx.fillText(d[0], destX - modulePxW * 4, destY + destH + 2);
                ctx.textAlign = 'center';
                var leftStart = destX + modulePxW * 3;
                ctx.fillText(d.substr(1, 6), leftStart + modulePxW * 21, destY + destH + 2);
                var rightStart = destX + modulePxW * (3 + 42 + 5);
                ctx.fillText(d.substr(7, 6), rightStart + modulePxW * 21, destY + destH + 2);
            } else {
                ctx.fillText(analise.digits, destX + destW / 2, destY + destH + 2);
            }
            ctx.textAlign = 'left';
        }
    } else if (ean) {
        ctx.fillStyle = 'rgba(239,83,80,0.15)';
        ctx.fillRect(toX(barX), toY(barY), labelWdots * 0.55 * scale, barH * scale);
        ctx.fillStyle = '#ef5350';
        ctx.font = Math.max(9, 10 * scale) + 'px sans-serif';
        ctx.textBaseline = 'middle';
        ctx.textAlign = 'center';
        var motivo = analise.status === 'invalido' ? 'EAN inválido' : 'sem código';
        ctx.fillText(motivo, toX(barX) + labelWdots * 0.55 * scale / 2, toY(barY) + barH * scale / 2);
        ctx.textAlign = 'left';
    }

    ctx.fillStyle = 'rgba(0,0,0,0.4)';
    ctx.font = '10px sans-serif';
    ctx.textBaseline = 'top';
    ctx.fillText('0,0', offsetX + 2, offsetY + 2);
    ctx.textBaseline = 'bottom';
    ctx.textAlign = 'right';
    ctx.fillText(labelWdots + '×' + labelHdots + ' dots', offsetX + labelPxW - 2, offsetY + labelPxH - 2);
    ctx.textAlign = 'left';

    var info = document.getElementById('previewInfo');
    if (info) {
        var eanInfo = analise.status === 'vazio' ? '' : ' · ' + analise.msg;
        info.textContent = sizeW + '×' + sizeH + 'mm = ' + labelWdots + '×' + labelHdots + ' dots · GAP ' + gapMm + 'mm' + eanInfo + ' · zoom ' + (scale * 100).toFixed(0) + '%';
        info.style.color = '#aaa';
        if (analise.status === 'ok')        info.style.color = '#81c784';
        if (analise.status === 'invalido')  info.style.color = '#ffb74d';
        if (analise.status === 'generico')  info.style.color = '#ef5350';
    }

    var aviso = document.getElementById('bmpAtivoAviso');
    if (aviso) {
        aviso.style.display = (bmpTargetBytes && logoBytes === bmpTargetBytes) ? 'block' : 'none';
    }
}

var _previewTimer = null;
function drawPreviewDebounced() {
    clearTimeout(_previewTimer);
    _previewTimer = setTimeout(drawPreview, 80);
}

function bindPreview() {
    var ids = [
        'empresa','modelo','peca','data','ean','comLogo',
        'sizeW','sizeH','gapMm','gapOffset','direction',
        'empX','empY','fontEmp','modX','modY','fontMod',
        'pecaX','pecaY','fontPeca','dataX','dataY','fontData',
        'bmpX','bmpY','bmpW','bmpH','bmpMode',
        'barX','barY','barH','barRead','barType','barNarrow','barWide','barWide2'
    ];
    ids.forEach(function(id) {
        var el = document.getElementById(id);
        if (el) {
            el.addEventListener('input', drawPreviewDebounced);
            el.addEventListener('change', drawPreviewDebounced);
        }
    });
}

document.getElementById('bmpFile').addEventListener('change', function(e) {
    var file = e.target.files && e.target.files[0];
    if (file) carregarImagemBitmap(file);
});

var dropZone = document.getElementById('bmpDrop');
dropZone.addEventListener('dragover', function(e) { e.preventDefault(); dropZone.classList.add('over'); });
dropZone.addEventListener('dragleave', function() { dropZone.classList.remove('over'); });
dropZone.addEventListener('drop', function(e) {
    e.preventDefault();
    dropZone.classList.remove('over');
    var file = e.dataTransfer.files && e.dataTransfer.files[0];
    if (file && file.type.startsWith('image/')) carregarImagemBitmap(file);
});

document.addEventListener('paste', function(e) {
    var items = e.clipboardData && e.clipboardData.items;
    if (!items) return;
    for (var i = 0; i < items.length; i++) {
        if (items[i].type.startsWith('image/')) {
            carregarImagemBitmap(items[i].getAsFile());
            break;
        }
    }
});

['bmpTargetW','bmpTargetH','bmpThreshold','bmpDither','bmpInverter',
 'bmpQualidade','bmpAutoContraste','bmpNitidez',
 'bmpRemoverFundo','bmpCorFundo','bmpToleranciaFundo','bmpToleranciaGlobal',
 'bmpSuavizarBorda','bmpCorteMargem','bmpDownsampleGradual'].forEach(function(id) {
    var el = document.getElementById(id);
    if (el) {
        el.addEventListener('input',  function() { processarBitmap(); });
        el.addEventListener('change', function() { processarBitmap(); });
    }
});

function atualizarUIModoFundo() {
    var hint = document.getElementById('bmpFundoHint');
    var v = document.getElementById('bmpRemoverFundo').value;
    var corRow = document.getElementById('bmpCorFundoRow');
    var tolGlobalRow = document.getElementById('bmpToleranciaRow');

    if (v === 'cor') {
        corRow.style.display = 'flex';
        tolGlobalRow.style.display = 'none';
        hint.innerHTML = '<strong>Cor específica:</strong> remove pixels próximos da cor escolhida usando a tolerância ao lado.';
    } else if (v === 'cantos') {
        corRow.style.display = 'none';
        tolGlobalRow.style.display = 'block';
        hint.innerHTML = '<strong>Cantos:</strong> remove o fundo conectado às 4 bordas usando a tolerância global.';
    } else if (v === 'claro') {
        corRow.style.display = 'none';
        tolGlobalRow.style.display = 'block';
        hint.innerHTML = '<strong>Fundo claro:</strong> remove pixels claros/brancos de toda a imagem conforme a tolerância global.';
    } else if (v === 'escuro') {
        corRow.style.display = 'none';
        tolGlobalRow.style.display = 'block';
        hint.innerHTML = '<strong>Fundo escuro:</strong> remove pixels escuros/pretos de toda a imagem conforme a tolerância global.';
    } else {
        corRow.style.display = 'none';
        tolGlobalRow.style.display = 'block';
        hint.innerHTML = '<strong>Nenhum:</strong> mantém o fundo original da imagem.';
    }
}

document.getElementById('bmpRemoverFundo').addEventListener('change', function() {
    atualizarUIModoFundo();
    processarBitmap();
});

document.getElementById('bmpToleranciaFundo').addEventListener('input', function() {
    document.getElementById('bmpToleranciaValor').textContent = this.value;
    document.getElementById('bmpToleranciaGlobal').value = this.value;
    document.getElementById('bmpToleranciaGlobalValor').textContent = this.value;
});
document.getElementById('bmpToleranciaGlobal').addEventListener('input', function() {
    document.getElementById('bmpToleranciaGlobalValor').textContent = this.value;
    document.getElementById('bmpToleranciaFundo').value = this.value;
    document.getElementById('bmpToleranciaValor').textContent = this.value;
});

function carregarImagemBitmap(file) {
    if (!file) return;
    if (file.size > MAX_FILE_BYTES) {
        logStatus('Imagem muito grande (' + (file.size / 1048576).toFixed(1) + ' MB). Limite: 15 MB.', 'err');
        return;
    }

    if (bmpOriginalObjectUrl) {
        try { URL.revokeObjectURL(bmpOriginalObjectUrl); } catch (_) {}
        bmpOriginalObjectUrl = null;
    }

    var url = URL.createObjectURL(file);
    bmpOriginalObjectUrl = url;
    var img = new Image();
    img.onload = function() {
        var w = img.naturalWidth || img.width;
        var h = img.naturalHeight || img.height;
        if (w > MAX_SAFE_DIM || h > MAX_SAFE_DIM) {
            var escala = Math.min(MAX_SAFE_DIM / w, MAX_SAFE_DIM / h);
            var c = document.createElement('canvas');
            c.width = Math.max(1, Math.round(w * escala));
            c.height = Math.max(1, Math.round(h * escala));
            var ctx = c.getContext('2d');
            ctx.imageSmoothingEnabled = true;
            ctx.imageSmoothingQuality = 'high';
            ctx.drawImage(img, 0, 0, c.width, c.height);

            var clampedImg = new Image();
            clampedImg.onload = function() {
                bmpOriginalImg = clampedImg;
                document.getElementById('bmpStatus').textContent =
                    'Alta resolução (' + w + '×' + h + 'px) reduzida com segurança para ' +
                    clampedImg.width + '×' + clampedImg.height + 'px';
                desenharOriginal(bmpOriginalImg);
                processarBitmap();
            };
            clampedImg.src = c.toDataURL('image/png');
            return;
        }

        bmpOriginalImg = img;
        var pesoKb = (file.size / 1024).toFixed(0);
        document.getElementById('bmpStatus').textContent =
            'Imagem carregada: ' + w + '×' + h + 'px (' + pesoKb + ' KB)';
        desenharOriginal(img);
        processarBitmap();
    };
    img.onerror = function() {
        logStatus('Não foi possível decodificar a imagem selecionada.', 'err');
    };
    img.src = url;
}

function desenharOriginal(img) {
    var canvas = document.getElementById('bmpOriginal');
    var ctx = canvas.getContext('2d');
    var maxW = 200, maxH = 200;
    var ratio = Math.min(maxW / img.width, maxH / img.height);
    canvas.width = Math.max(1, Math.round(img.width * ratio));
    canvas.height = Math.max(1, Math.round(img.height * ratio));
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
}

function cortarBordasVazias(canvas) {
    var ctx = canvas.getContext('2d');
    var w = canvas.width, h = canvas.height;
    var d = ctx.getImageData(0, 0, w, h).data;

    var top = h, bottom = -1, left = w, right = -1;
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var i = (y * w + x) * 4;
            var a = d[i + 3];
            var lum = 0.299 * d[i] + 0.587 * d[i + 1] + 0.114 * d[i + 2];
            if (a > 24 && lum < 248) {
                if (y < top) top = y;
                if (y > bottom) bottom = y;
                if (x < left) left = x;
                if (x > right) right = x;
            }
        }
    }

    if (bottom < top || right < left) return canvas;

    var pad = 2;
    top = Math.max(0, top - pad);
    left = Math.max(0, left - pad);
    bottom = Math.min(h - 1, bottom + pad);
    right = Math.min(w - 1, right + pad);

    var cw = right - left + 1;
    var ch = bottom - top + 1;
    if (cw >= w && ch >= h) return canvas;

    var out = document.createElement('canvas');
    out.width = cw;
    out.height = ch;
    out.getContext('2d').drawImage(canvas, left, top, cw, ch, 0, 0, cw, ch);
    return out;
}

function redimensionarAltaResolucao(srcCanvas, dstW, dstH, gradual) {
    var cur = document.createElement('canvas');
    cur.width = srcCanvas.width;
    cur.height = srcCanvas.height;
    var curCtx = cur.getContext('2d');
    curCtx.clearRect(0, 0, cur.width, cur.height);
    curCtx.imageSmoothingEnabled = true;
    curCtx.imageSmoothingQuality = 'high';
    curCtx.drawImage(srcCanvas, 0, 0);

    if (gradual) {
        while (cur.width > dstW * 2 || cur.height > dstH * 2) {
            var nextW = cur.width > dstW * 2 ? Math.max(dstW, Math.floor(cur.width / 2)) : cur.width;
            var nextH = cur.height > dstH * 2 ? Math.max(dstH, Math.floor(cur.height / 2)) : cur.height;
            var tmp = document.createElement('canvas');
            tmp.width = nextW;
            tmp.height = nextH;
            var tmpCtx = tmp.getContext('2d');
            tmpCtx.clearRect(0, 0, nextW, nextH);
            tmpCtx.imageSmoothingEnabled = true;
            tmpCtx.imageSmoothingQuality = 'high';
            tmpCtx.drawImage(cur, 0, 0, nextW, nextH);
            cur = tmp;
        }
    }

    var finalCanvas = document.createElement('canvas');
    finalCanvas.width = dstW;
    finalCanvas.height = dstH;
    var fCtx = finalCanvas.getContext('2d');
    fCtx.clearRect(0, 0, dstW, dstH);
    fCtx.imageSmoothingEnabled = true;
    fCtx.imageSmoothingQuality = 'high';
    fCtx.drawImage(cur, 0, 0, dstW, dstH);
    return finalCanvas;
}

function canvasOriginalRGBA() {
    var c = document.createElement('canvas');
    c.width = bmpOriginalImg.width;
    c.height = bmpOriginalImg.height;
    var ctx = c.getContext('2d');
    ctx.clearRect(0, 0, c.width, c.height);
    ctx.drawImage(bmpOriginalImg, 0, 0);
    return c;
}

function removerFundoCantos(canvas, tolerancia, suavizar) {
    var ctx = canvas.getContext('2d');
    var w = canvas.width, h = canvas.height;
    var img = ctx.getImageData(0, 0, w, h);
    var d = img.data;

    function corPx(x, y) {
        var i = (y * w + x) * 4;
        return [d[i], d[i + 1], d[i + 2], d[i + 3]];
    }

    var sementes = [];
    for (var x = 0; x < w; x++) {
        sementes.push([x, 0]);
        sementes.push([x, h - 1]);
    }
    for (var y = 0; y < h; y++) {
        sementes.push([0, y]);
        sementes.push([w - 1, y]);
    }

    var coresRef = [corPx(0, 0), corPx(w - 1, 0), corPx(0, h - 1), corPx(w - 1, h - 1)];
    var visitado = new Uint8Array(w * h);
    var fila = new Int32Array(w * h * 2);
    var head = 0, tail = 0;

    for (var s = 0; s < sementes.length; s++) {
        var sx = sementes[s][0], sy = sementes[s][1];
        var sIdx = sy * w + sx;
        if (!visitado[sIdx]) {
            visitado[sIdx] = 1;
            fila[tail++] = sx;
            fila[tail++] = sy;
        }
    }

    var tol = Math.max(1, tolerancia);
    var tol2 = tol * tol * 3;
    var removidos = 0;

    while (head < tail) {
        var px = fila[head++];
        var py = fila[head++];
        var i = (py * w + px) * 4;
        var r = d[i], g = d[i + 1], b = d[i + 2], a = d[i + 3];

        if (a <= 10) {
            if (a !== 0) { d[i + 3] = 0; removidos++; }
        } else {
            var bateu = false;
            for (var k = 0; k < coresRef.length; k++) {
                var c = coresRef[k];
                if (c[3] <= 10) continue;
                var dr = r - c[0], dg = g - c[1], db = b - c[2];
                if (dr * dr + dg * dg + db * db <= tol2) {
                    bateu = true;
                    break;
                }
            }
            if (!bateu) continue;
            d[i + 3] = 0;
            removidos++;
        }

        if (px + 1 < w) { var n1 = py * w + (px + 1); if (!visitado[n1]) { visitado[n1] = 1; fila[tail++] = px + 1; fila[tail++] = py; } }
        if (px - 1 >= 0) { var n2 = py * w + (px - 1); if (!visitado[n2]) { visitado[n2] = 1; fila[tail++] = px - 1; fila[tail++] = py; } }
        if (py + 1 < h) { var n3 = (py + 1) * w + px; if (!visitado[n3]) { visitado[n3] = 1; fila[tail++] = px; fila[tail++] = py + 1; } }
        if (py - 1 >= 0) { var n4 = (py - 1) * w + px; if (!visitado[n4]) { visitado[n4] = 1; fila[tail++] = px; fila[tail++] = py - 1; } }
    }

    if (suavizar && removidos > 0) {
        var copiaAlpha = new Uint8ClampedArray(w * h);
        for (var p = 0; p < w * h; p++) copiaAlpha[p] = d[p * 4 + 3];

        for (var y2 = 1; y2 < h - 1; y2++) {
            for (var x2 = 1; x2 < w - 1; x2++) {
                var idx2 = y2 * w + x2;
                if (copiaAlpha[idx2] === 0) continue;
                var vizTransparente = 0;
                for (var dy = -1; dy <= 1; dy++) {
                    for (var dx = -1; dx <= 1; dx++) {
                        if (copiaAlpha[(y2 + dy) * w + (x2 + dx)] === 0) vizTransparente++;
                    }
                }
                if (vizTransparente >= 3) {
                    var lumin = 0.299 * d[idx2 * 4] + 0.587 * d[idx2 * 4 + 1] + 0.114 * d[idx2 * 4 + 2];
                    if (lumin > 180) {
                        d[idx2 * 4 + 3] = Math.round(copiaAlpha[idx2] * 0.35);
                    }
                }
            }
        }
    }

    ctx.putImageData(img, 0, 0);
    return removidos;
}

function removerFundoCor(canvas, corHex, tolerancia, suavizar) {
    var ctx = canvas.getContext('2d');
    var w = canvas.width, h = canvas.height;
    var img = ctx.getImageData(0, 0, w, h);
    var d = img.data;

    var cr = parseInt(corHex.substr(1, 2), 16);
    var cg = parseInt(corHex.substr(3, 2), 16);
    var cb = parseInt(corHex.substr(5, 2), 16);
    var tol = Math.max(1, tolerancia);
    var tol2 = tol * tol * 3;
    var removidos = 0;

    for (var i = 0; i < d.length; i += 4) {
        if (d[i + 3] === 0) continue;
        var dr = d[i] - cr, dg = d[i + 1] - cg, db = d[i + 2] - cb;
        var dist2 = dr * dr + dg * dg + db * db;
        if (dist2 <= tol2) {
            if (suavizar) {
                var dist = Math.sqrt(dist2);
                var maxDist = Math.sqrt(tol2);
                if (dist > maxDist * 0.75) {
                    var fator = (dist - maxDist * 0.75) / (maxDist * 0.25);
                    d[i + 3] = Math.round(d[i + 3] * fator);
                    if (d[i + 3] < 24) { d[i + 3] = 0; removidos++; }
                } else {
                    d[i + 3] = 0;
                    removidos++;
                }
            } else {
                d[i + 3] = 0;
                removidos++;
            }
        }
    }
    ctx.putImageData(img, 0, 0);
    return removidos;
}

function removerFundoClaro(canvas, tolerancia, suavizar) {
    var ctx = canvas.getContext('2d');
    var w = canvas.width, h = canvas.height;
    var img = ctx.getImageData(0, 0, w, h);
    var d = img.data;
    var removidos = 0;
    var tol = Math.max(1, tolerancia);
    var limite = 255 - tol;

    for (var i = 0; i < d.length; i += 4) {
        if (d[i + 3] === 0) continue;
        var lumin = 0.299 * d[i] + 0.587 * d[i + 1] + 0.114 * d[i + 2];
        if (lumin >= limite) {
            if (suavizar && lumin < 255) {
                var fator = Math.max(0, Math.min(1, (255 - lumin) / tol));
                d[i + 3] = Math.round(d[i + 3] * fator);
                if (d[i + 3] < 24) { d[i + 3] = 0; removidos++; }
            } else {
                d[i + 3] = 0;
                removidos++;
            }
        }
    }
    ctx.putImageData(img, 0, 0);
    return removidos;
}

function removerFundoEscuro(canvas, tolerancia, suavizar) {
    var ctx = canvas.getContext('2d');
    var w = canvas.width, h = canvas.height;
    var img = ctx.getImageData(0, 0, w, h);
    var d = img.data;
    var removidos = 0;
    var tol = Math.max(1, tolerancia);

    for (var i = 0; i < d.length; i += 4) {
        if (d[i + 3] === 0) continue;
        var lumin = 0.299 * d[i] + 0.587 * d[i + 1] + 0.114 * d[i + 2];
        if (lumin <= tol) {
            if (suavizar && lumin > 0) {
                var fator = Math.max(0, Math.min(1, lumin / tol));
                d[i + 3] = Math.round(d[i + 3] * fator);
                if (d[i + 3] < 24) { d[i + 3] = 0; removidos++; }
            } else {
                d[i + 3] = 0;
                removidos++;
            }
        }
    }
    ctx.putImageData(img, 0, 0);
    return removidos;
}

function gerarSemFundo() {
    if (!bmpOriginalImg) return null;
    var canvas = canvasOriginalRGBA();
    var modo = document.getElementById('bmpRemoverFundo').value;
    var toleranciaFundo = parseInt(document.getElementById('bmpToleranciaFundo').value, 10);
    var toleranciaGlobal = parseInt(document.getElementById('bmpToleranciaGlobal').value, 10);
    if (isNaN(toleranciaFundo)) toleranciaFundo = 45;
    if (isNaN(toleranciaGlobal)) toleranciaGlobal = 45;
    var cor = document.getElementById('bmpCorFundo').value;
    var suavizar = document.getElementById('bmpSuavizarBorda').checked;

    if (modo === 'cantos') {
        removerFundoCantos(canvas, toleranciaGlobal, suavizar);
    } else if (modo === 'cor') {
        removerFundoCor(canvas, cor, toleranciaFundo, suavizar);
    } else if (modo === 'claro') {
        removerFundoClaro(canvas, toleranciaGlobal, suavizar);
    } else if (modo === 'escuro') {
        removerFundoEscuro(canvas, toleranciaGlobal, suavizar);
    }

    if (document.getElementById('bmpCorteMargem') && document.getElementById('bmpCorteMargem').checked) {
        canvas = cortarBordasVazias(canvas);
    }

    return canvas;
}

function desenharSemFundo(canvasOriginal) {
    var canvas = document.getElementById('bmpSemFundo');
    var ctx = canvas.getContext('2d');
    var maxW = 200, maxH = 200;
    var ratio = Math.min(maxW / canvasOriginal.width, maxH / canvasOriginal.height);
    canvas.width = Math.max(1, Math.round(canvasOriginal.width * ratio));
    canvas.height = Math.max(1, Math.round(canvasOriginal.height * ratio));
    ctx.clearRect(0, 0, canvas.width, canvas.height);
    ctx.imageSmoothingEnabled = true;
    ctx.imageSmoothingQuality = 'high';
    ctx.drawImage(canvasOriginal, 0, 0, canvas.width, canvas.height);
}

function detectarTipoImagem(gray, w, h) {
    var min = 255, max = 0;
    var hist = new Uint32Array(256);
    for (var i = 0; i < gray.length; i++) {
        var v = gray[i];
        if (v < min) min = v;
        if (v > max) max = v;
        hist[Math.round(v)]++;
    }
    var total = w * h;
    var picos = 0;
    for (var b = 0; b < 256; b += 8) {
        var soma = 0;
        for (var k = 0; k < 8; k++) soma += hist[b + k];
        if (soma > total * 0.15) picos++;
    }
    if (picos <= 3) {
        var media = 0;
        for (var i = 0; i < gray.length; i++) media += gray[i];
        media /= gray.length;
        if (media > 200 || media < 55) return 'texto';
        return 'logo';
    }
    return 'foto';
}

function aplicarAutoContraste(gray) {
    var min = 255, max = 0;
    var hist = new Uint32Array(256);
    for (var i = 0; i < gray.length; i++) {
        var v = Math.round(gray[i]);
        if (v < 0) v = 0; if (v > 255) v = 255;
        hist[v]++;
        if (v < min) min = v;
        if (v > max) max = v;
    }
    var total = gray.length;
    var p1 = 0, p99 = 255;
    var acc = 0;
    for (var i = 0; i < 256; i++) { acc += hist[i]; if (acc >= total * 0.01) { p1 = i; break; } }
    acc = 0;
    for (var i = 255; i >= 0; i--) { acc += hist[i]; if (acc >= total * 0.01) { p99 = i; break; } }
    if (p99 <= p1) return;
    var range = p99 - p1;
    for (var i = 0; i < gray.length; i++) {
        var v = (gray[i] - p1) * 255 / range;
        gray[i] = v < 0 ? 0 : (v > 255 ? 255 : v);
    }
}

function aplicarUnsharp(gray, w, h, forca) {
    if (!forca || forca <= 0) return;
    var orig = new Float32Array(gray);
    var blur = new Float32Array(w * h);
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var soma = 0, count = 0;
            for (var dy = -1; dy <= 1; dy++) {
                for (var dx = -1; dx <= 1; dx++) {
                    var ny = y + dy, nx = x + dx;
                    if (ny >= 0 && ny < h && nx >= 0 && nx < w) {
                        soma += orig[ny * w + nx];
                        count++;
                    }
                }
            }
            blur[y * w + x] = soma / count;
        }
    }
    for (var i = 0; i < gray.length; i++) {
        var v = orig[i] + forca * (orig[i] - blur[i]);
        gray[i] = v < 0 ? 0 : (v > 255 ? 255 : v);
    }
}

function aplicarThresholdAdaptativo(gray, w, h, offset) {
    var janela = Math.max(8, Math.floor(Math.min(w, h) / 6));
    var off = offset || 0;
    var integral = new Float64Array((w + 1) * (h + 1));
    for (var y = 1; y <= h; y++) {
        var linhaSoma = 0;
        for (var x = 1; x <= w; x++) {
            var v = gray[(y - 1) * w + (x - 1)];
            linhaSoma += v;
            integral[y * (w + 1) + x] = integral[(y - 1) * (w + 1) + x] + linhaSoma;
        }
    }
    var metade = Math.floor(janela / 2);
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var x0 = Math.max(0, x - metade);
            var y0 = Math.max(0, y - metade);
            var x1 = Math.min(w, x + metade + 1);
            var y1 = Math.min(h, y + metade + 1);
            var area = (x1 - x0) * (y1 - y0);
            var somaLocal =
                integral[y1 * (w + 1) + x1]
              - integral[y0 * (w + 1) + x1]
              - integral[y1 * (w + 1) + x0]
              + integral[y0 * (w + 1) + x0];
            var media = somaLocal / area;
            var limiar = media - off;
            gray[y * w + x] = (gray[y * w + x] < limiar) ? 0 : 255;
        }
    }
}

function processarBitmap() {
    if (!bmpOriginalImg) {
        document.getElementById('bmpStatus').textContent = 'Carregue uma imagem primeiro.';
        return;
    }

    var targetW = Math.max(8, Math.min(800, parseInt(document.getElementById('bmpTargetW').value) || 128));
    var targetH = Math.max(1, Math.min(1200, parseInt(document.getElementById('bmpTargetH').value) || 128));
    var threshold = Math.max(0, Math.min(255, parseInt(document.getElementById('bmpThreshold').value) || 128));
    var dither = document.getElementById('bmpDither').value;
    var inverter = document.getElementById('bmpInverter').checked;
    var modo = document.getElementById('bmpQualidade').value;
    var modoFundo = document.getElementById('bmpRemoverFundo').value;
    var autoContraste = document.getElementById('bmpAutoContraste').checked;
    var nitidez = document.getElementById('bmpNitidez').checked;
    var gradual = document.getElementById('bmpDownsampleGradual') ? document.getElementById('bmpDownsampleGradual').checked : true;

    var canvasSemFundo = gerarSemFundo();
    desenharSemFundo(canvasSemFundo);

    var tmp = redimensionarAltaResolucao(canvasSemFundo, targetW, targetH, gradual);
    var tmpCtx = tmp.getContext('2d');

    var imgData = tmpCtx.getImageData(0, 0, targetW, targetH);
    var gray = new Float32Array(targetW * targetH);
    for (var i = 0; i < imgData.data.length; i += 4) {
        var r = imgData.data[i];
        var g = imgData.data[i + 1];
        var b = imgData.data[i + 2];
        var a = imgData.data[i + 3] / 255;
        var lum = (0.299 * r + 0.587 * g + 0.114 * b);
        gray[i / 4] = lum * a + 255 * (1 - a);
    }

    var tipo = modo;
    if (modo === 'auto') tipo = detectarTipoImagem(gray, targetW, targetH);

    if (tipo === 'logo' || tipo === 'texto') {
        if (autoContraste) aplicarAutoContraste(gray);
        if (nitidez) aplicarUnsharp(gray, targetW, targetH, 0.8);
        if (tipo === 'texto') {
            aplicarThresholdAdaptativo(gray, targetW, targetH, 12);
        } else {
            if (dither === 'floyd') aplicarFloydSteinberg(gray, targetW, targetH, threshold);
            else if (dither === 'bayer') aplicarBayer(gray, targetW, targetH, threshold);
        }
    } else {
        if (autoContraste) aplicarAutoContraste(gray);
        if (dither === 'floyd') aplicarFloydSteinberg(gray, targetW, targetH, threshold);
        else if (dither === 'bayer') aplicarBayer(gray, targetW, targetH, threshold);
    }

    var bytesPerRow = Math.ceil(targetW / 8);
    var totalBytes = bytesPerRow * targetH;
    var bytes = new Uint8Array(totalBytes);

    for (var y = 0; y < targetH; y++) {
        for (var x = 0; x < targetW; x++) {
            var lum = gray[y * targetW + x];
            var isBlack;
            if (tipo === 'texto') {
                isBlack = (lum < 128);
            } else if ((tipo === 'logo' || tipo === 'foto') && (dither === 'floyd' || dither === 'bayer')) {
                isBlack = (lum < 128);
            } else {
                isBlack = (lum < threshold);
            }
            if (inverter) isBlack = !isBlack;
            if (isBlack) {
                var byteIdx = y * bytesPerRow + Math.floor(x / 8);
                var bit = 7 - (x % 8);
                bytes[byteIdx] |= (1 << bit);
            }
        }
    }

    bmpTargetBytes = bytes;
    bmpTargetBytesPerRow = bytesPerRow;
    bmpTargetH = targetH;

    if (!logoBytes) {
        logoBytes = bmpTargetBytes;
        logoW = bmpTargetBytesPerRow;
        logoH = bmpTargetH;
        document.getElementById('bmpW').value = logoW;
        document.getElementById('bmpH').value = logoH;
    } else if (logoBytes === bmpTargetBytes) {
        logoW = bmpTargetBytesPerRow;
        logoH = bmpTargetH;
        document.getElementById('bmpW').value = logoW;
        document.getElementById('bmpH').value = logoH;
    }

    desenharResultado(bytes, bytesPerRow, targetW, targetH);
    gerarSaidas(bytes, bytesPerRow, targetH);

    if (logoBytes === bmpTargetBytes) {
        salvarBitmapAtivo();
    }

    var tipoLabel = { logo: 'Logo/ícone', texto: 'Texto', foto: 'Foto' }[tipo] || tipo;
    document.getElementById('bmpStatus').textContent =
        'Origem: ' + bmpOriginalImg.width + '×' + bmpOriginalImg.height + 'px → ' +
        targetW + '×' + targetH + ' dots (' + bytesPerRow + 'B × ' + targetH + 'L = ' + totalBytes + ' bytes)' +
        ' · tipo: ' + tipoLabel +
        (modoFundo !== 'nenhum' ? ' · fundo: ' + modoFundo : '') +
        (inverter ? ' · inversão ativa' : '');

    drawPreview();
}

function aplicarFloydSteinberg(gray, w, h, threshold) {
    var err = new Float32Array(w * h);
    for (var i = 0; i < gray.length; i++) err[i] = gray[i];
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var i = y * w + x;
            var old = err[i];
            var novo = old < threshold ? 0 : 255;
            var erro = old - novo;
            err[i] = novo;
            if (x + 1 < w)                err[i + 1]     += erro * 7 / 16;
            if (x - 1 >= 0 && y + 1 < h)  err[i + w - 1] += erro * 3 / 16;
            if (y + 1 < h)                err[i + w]     += erro * 5 / 16;
            if (x + 1 < w && y + 1 < h)   err[i + w + 1] += erro * 1 / 16;
        }
    }
    for (var i = 0; i < gray.length; i++) gray[i] = err[i];
}

function aplicarBayer(gray, w, h, threshold) {
    var bayer = [[0,8,2,10],[12,4,14,6],[3,11,1,9],[15,7,13,5]];
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var i = y * w + x;
            var t = (bayer[y % 4][x % 4] + 0.5) * (255 / 16);
            gray[i] = (gray[i] + t - 128) < threshold ? 0 : 255;
        }
    }
}

function desenharResultado(bytes, bytesPerRow, w, h) {
    var canvas = document.getElementById('bmpResultado');
    var ctx = canvas.getContext('2d');
    var maxW = 200, maxH = 200;
    var scale = Math.min(maxW / w, maxH / h, 4);
    canvas.width = Math.max(1, Math.round(w * scale));
    canvas.height = Math.max(1, Math.round(h * scale));

    ctx.fillStyle = '#fff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.fillStyle = '#000';
    for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
            var byteIdx = y * bytesPerRow + Math.floor(x / 8);
            var bit = 7 - (x % 8);
            if ((bytes[byteIdx] >> bit) & 1) {
                ctx.fillRect(Math.floor(x * scale), Math.floor(y * scale), Math.ceil(scale), Math.ceil(scale));
            }
        }
    }
}

function bytesParaBase64(bytes) {
    var chunk = 0x8000;
    var partes = [];
    for (var i = 0; i < bytes.length; i += chunk) {
        partes.push(String.fromCharCode.apply(null, bytes.subarray(i, i + chunk)));
    }
    return btoa(partes.join(''));
}

function gerarSaidas(bytes, bytesPerRow, h) {
    var inverterAtivo = document.getElementById('bmpInverter').checked;
    var modo = document.getElementById('bmpQualidade').value;
    var modoFundo = document.getElementById('bmpRemoverFundo').value;

    var hexArr = [];
    for (var i = 0; i < bytes.length; i++) {
        hexArr.push('0x' + bytes[i].toString(16).toUpperCase().padStart(2, '0'));
    }
    var hexStr = '';
    for (var i = 0; i < hexArr.length; i++) {
        hexStr += hexArr[i] + ', ';
        if ((i + 1) % 12 === 0) hexStr += '\n';
    }
    hexStr = hexStr.trim().replace(/,$/, '');
    document.getElementById('bmpHexOutput').value = hexStr;

    var tspl = 'BITMAP 0,0,' + bytesPerRow + ',' + h + ',0,\n' + hexStr;
    document.getElementById('bmpTsplOutput').value = tspl;

    var linhas = [];
    for (var i = 0; i < hexArr.length; i += 12) {
        linhas.push('  ' + hexArr.slice(i, i + 12).join(', ') + (i + 12 < hexArr.length ? ',' : ''));
    }
    var php = '<?php\n'
            + '// Array gerado pela Ferramenta de Bitmap TSPL\n'
            + '// Tamanho: ' + bytesPerRow + ' bytes/linha × ' + h + ' linhas = ' + bytes.length + ' bytes\n'
            + '// Modo: ' + modo + ' · Fundo: ' + modoFundo + ' · Inversão: ' + (inverterAtivo ? 'SIM' : 'não') + '\n'
            + '$logo_w = ' + bytesPerRow + ';\n'
            + '$logo_h = ' + h + ';\n'
            + '$logo_empresa = [\n' + linhas.join('\n') + '\n];\n';
    document.getElementById('bmpPhpOutput').value = php;
}

function copiarArrayHex() {
    var txt = document.getElementById('bmpHexOutput').value;
    if (!txt) { logStatus('Converta uma imagem primeiro.', 'warn'); return; }
    navigator.clipboard.writeText(txt).then(
        function() { logStatus('Array HEX copiado!', 'ok'); },
        function() { logStatus('Não foi possível copiar.', 'err'); }
    );
}

function copiarComandoTSPL() {
    var txt = document.getElementById('bmpTsplOutput').value;
    if (!txt) { logStatus('Converta uma imagem primeiro.', 'warn'); return; }
    navigator.clipboard.writeText(txt).then(
        function() { logStatus('Comando TSPL copiado!', 'ok'); },
        function() { logStatus('Não foi possível copiar.', 'err'); }
    );
}

function copiarPHP() {
    var txt = document.getElementById('bmpPhpOutput').value;
    if (!txt) { logStatus('Converta uma imagem primeiro.', 'warn'); return; }
    navigator.clipboard.writeText(txt).then(
        function() { logStatus('Código PHP copiado!', 'ok'); },
        function() { logStatus('Não foi possível copiar.', 'err'); }
    );
}

function baixarArquivo(tipo) {
    if (!bmpTargetBytes) { logStatus('Converta uma imagem primeiro.', 'warn'); return; }
    var conteudo, nome, mime;
    if (tipo === 'hex') {
        conteudo = document.getElementById('bmpHexOutput').value;
        nome = 'bitmap_hex.txt';
        mime = 'text/plain';
    } else {
        conteudo = document.getElementById('bmpPhpOutput').value;
        nome = 'bitmap_logo.php';
        mime = 'application/x-php';
    }
    var blob = new Blob([conteudo], { type: mime });
    var url = URL.createObjectURL(blob);
    var a = document.createElement('a');
    a.href = url;
    a.download = nome;
    a.click();
    URL.revokeObjectURL(url);
    logStatus('Download: ' + nome, 'ok');
}

function salvarBitmapAtivo() {
    if (!bmpTargetBytes) {
        localStorage.removeItem(STORAGE_BITMAP);
        return;
    }
    try {
        localStorage.setItem(STORAGE_BITMAP, JSON.stringify({
            b64: bytesParaBase64(bmpTargetBytes),
            w: bmpTargetBytesPerRow,
            h: bmpTargetH
        }));
    } catch (e) {
        logStatus('Bitmap grande demais para salvar na sessão.', 'warn');
    }
}

function carregarBitmapAtivo() {
    try {
        var raw = localStorage.getItem(STORAGE_BITMAP);
        if (!raw) return;
        var data = JSON.parse(raw);
        if (!data.w || !data.h) return;

        var bytes = null;
        if (data.b64) {
            var bin = atob(data.b64);
            bytes = new Uint8Array(bin.length);
            for (var i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
        } else if (data.bytes) {
            var hexArray = data.bytes.split(',');
            bytes = new Uint8Array(hexArray.length);
            for (var j = 0; j < hexArray.length; j++) {
                bytes[j] = parseInt(hexArray[j].replace('0x', ''), 16);
            }
        }
        if (!bytes) return;

        bmpTargetBytes = bytes;
        bmpTargetBytesPerRow = data.w;
        bmpTargetH = data.h;
        logoBytes = bytes;
        logoW = data.w;
        logoH = data.h;
        document.getElementById('bmpW').value = data.w;
        document.getElementById('bmpH').value = data.h;
        drawPreview();
        logStatus('Bitmap personalizado restaurado da sessão anterior.', 'info');
    } catch (_) {}
}

async function usarBitmapNaEtiqueta() {
    if (!bmpTargetBytes) { logStatus('Converta uma imagem primeiro.', 'warn'); return; }

    if (!confirm('Isso vai SUBSTITUIR o arquivo bitmap_logo.php na raiz do site.\n\nO arquivo atual será salvo como bitmap_logo.php.bak.\n\nContinuar?')) {
        return;
    }

    var fd = new FormData();
    fd.append('acao', 'salvar_bitmap');
    fd.append('csrf', CSRF_BITMAP);
    fd.append('bitmapW', bmpTargetBytesPerRow);
    fd.append('bitmapH', bmpTargetH);
    fd.append('bitmapDataB64', bytesParaBase64(bmpTargetBytes));

    try {
        logStatus('Enviando bitmap para o servidor...', 'info');
        var res = await fetch(ENDPOINT, { method: 'POST', body: fd });
        var json = await res.json();

        if (json.status === 'erro') {
            logStatus('Erro: ' + (json.msg || 'desconhecido'), 'err');
            return;
        }

        logoBytes = bmpTargetBytes;
        logoW = bmpTargetBytesPerRow;
        logoH = bmpTargetH;
        document.getElementById('bmpW').value = logoW;
        document.getElementById('bmpH').value = logoH;
        salvarConfig();
        salvarBitmapAtivo();
        drawPreview();

        logStatus('✅ bitmap_logo.php substituído na raiz (' + json.bytes + ' bytes · ' + json.w + '×' + json.h + ' dots). Backup: bitmap_logo.php.bak', 'ok');
    } catch (err) {
        logStatus('Erro ao salvar no servidor: ' + err.message, 'err');
    }
}

async function restaurarBackupBitmap() {
    if (!confirm('Restaurar o bitmap_logo.php anterior (do backup .bak)?')) return;

    var fd = new FormData();
    fd.append('acao', 'restaurar_bitmap');
    fd.append('csrf', CSRF_BITMAP);

    try {
        logStatus('Restaurando backup...', 'info');
        var res = await fetch(ENDPOINT, { method: 'POST', body: fd });
        var json = await res.json();
        if (json.status === 'erro') {
            logStatus('Erro: ' + (json.msg || 'desconhecido'), 'err');
            return;
        }
        logStatus('Backup restaurado. Recarregue a página para ver a logo original.', 'ok');
    } catch (err) {
        logStatus('Erro: ' + err.message, 'err');
    }
}

async function buscarPortas() {
    verificarSuporte();
    var lista = document.getElementById('listaPortas');
    lista.innerHTML = '';

    try {
        logStatus('Buscando portas já autorizadas...', 'info');
        var portas = await navigator.serial.getPorts();
        portasCache = portas;

        if (portas.length === 0) {
            logStatus('Nenhuma porta autorizada. Toque em "Selecionar Dispositivo".', 'warn');
            lista.innerHTML = '<div class="porta-item add" onclick="selecionarDispositivo()">' +
                '<span class="p-icon">➕</span>' +
                '<div class="p-body">' +
                    '<div class="p-title">Selecionar Dispositivo</div>' +
                    '<div class="p-info">Abre o seletor de dispositivos pareados</div>' +
                '</div></div>';
            return;
        }

        logStatus(portas.length + ' porta(s) encontrada(s). Toque para conectar.', 'info');

        portas.forEach(function(porta, i) {
            var info = porta.getInfo ? porta.getInfo() : {};
            var nomeSalvo = obterNome(porta, i);
            var nomeExibir = nomeSalvo || (info.usbVendorId
                ? 'USB ' + info.usbVendorId + ':' + info.usbProductId
                : 'Dispositivo #' + (i + 1));
            var conectada = (porta === portaSerial);

            var div = document.createElement('div');
            div.className = 'porta-item' + (conectada ? ' conectada' : '');
            div.innerHTML =
                '<span class="p-icon">🔌</span>' +
                '<div class="p-body">' +
                    '<div class="p-title">' + nomeExibir + '</div>' +
                    '<div class="p-info">' + (conectada ? '✅ Conectado' : (nomeSalvo ? 'Toque para conectar' : 'Toque para nomear e conectar')) + '</div>' +
                '</div>' +
                '<button class="p-edit" title="Renomear" onclick="event.stopPropagation(); renomearPorta(' + i + ')">✏️</button>';
            div.onclick = function() { conectarPorta(porta, div, i); };
            lista.appendChild(div);
        });

        var btnAdd = document.createElement('div');
        btnAdd.className = 'porta-item add';
        btnAdd.innerHTML =
            '<span class="p-icon">➕</span>' +
            '<div class="p-body">' +
                '<div class="p-title">Adicionar dispositivo</div>' +
                '<div class="p-info">Abre o seletor de pareados</div>' +
            '</div>';
        btnAdd.onclick = selecionarDispositivo;
        lista.appendChild(btnAdd);

    } catch (err) {
        logStatus('Erro ao buscar: ' + err.message, 'err');
    }
}

async function selecionarDispositivo() {
    try {
        logStatus('Abrindo lista de pareados...', 'info');
        var porta = await navigator.serial.requestPort({
            allowedBluetoothServiceClassIds: ['00001101-0000-1000-8000-00805f9b34fb']
        });
        if (porta) {
            await conectarPorta(porta);
            await buscarPortas();
        }
    } catch (err) {
        if (err.name === 'NotFoundError') {
            logStatus('Lista vazia/cancelada. Ligue o BT ANTES de abrir o Chrome e reinicie-o se necessário.', 'err');
        } else {
            logStatus('Erro: ' + err.message, 'err');
        }
    }
}

async function conectarPorta(porta, el, idx) {
    try {
        if (writer) {
            try { await writer.releaseLock(); } catch (_) {}
            try { await portaSerial.close(); } catch (_) {}
            writer = null;
            portaSerial = null;
        }

        portaSerial = porta;
        if (!porta.readable) await porta.open({ baudRate: 9600 });
        writer = porta.writable.getWriter();

        if (!obterNome(porta, idx)) {
            var sugestao = 'Goldensky_BT' + (idx !== undefined ? ' #' + (idx + 1) : '');
            var nome = prompt('Dê um nome para este dispositivo:', sugestao);
            if (nome && nome.trim()) {
                salvarNome(porta, nome.trim(), idx);
                if (el) {
                    var titulo = el.querySelector('.p-title');
                    if (titulo) titulo.textContent = nome.trim();
                }
            }
        }

        document.querySelectorAll('.porta-item').forEach(function(p) { p.classList.remove('conectada'); });
        if (el) {
            el.classList.add('conectada');
            var info = el.querySelector('.p-info');
            if (info) info.textContent = '✅ Conectado';
        }

        document.querySelectorAll('.btn-bt').forEach(function(b) { b.classList.remove('pulse'); });
        atualizarUIEstado(true);
        logStatus('Conectado com sucesso à impressora!', 'ok');
    } catch (err) {
        logStatus('Falha ao conectar: ' + err.message, 'err');
        writer = null;
        portaSerial = null;
        atualizarUIEstado(false);
    }
}

async function desconectarPorta() {
    cancelarFila = true;
    if (!portaSerial) {
        logStatus('Nenhuma porta conectada.', 'warn');
        atualizarUIEstado(false);
        return;
    }
    try {
        if (writer) { try { await writer.releaseLock(); } catch (_) {} writer = null; }
        try { await portaSerial.close(); } catch (_) {}
        portaSerial = null;

        document.querySelectorAll('.porta-item').forEach(function(p) { p.classList.remove('conectada'); });
        document.querySelectorAll('.porta-item .p-info').forEach(function(info) {
            if (info.textContent === '✅ Conectado') info.textContent = 'Toque para conectar';
        });
        document.querySelectorAll('.btn-bt').forEach(function(b) { b.classList.add('pulse'); });
        atualizarUIEstado(false);
        logStatus('Desconectado da impressora.', 'info');
    } catch (err) {
        logStatus('Erro ao desconectar: ' + err.message, 'err');
    }
}

async function renomearPorta(idx) {
    try {
        var portas = await navigator.serial.getPorts();
        portasCache = portas;
        var porta = portas[idx];
        if (!porta) return;
        var atual = obterNome(porta, idx) || 'Dispositivo #' + (idx + 1);
        var novo = prompt('Novo nome para este dispositivo:', atual);
        if (novo && novo.trim()) {
            salvarNome(porta, novo.trim(), idx);
            await buscarPortas();
            logStatus('Nome atualizado.', 'ok');
        }
    } catch (err) {
        logStatus('Erro ao renomear: ' + err.message, 'err');
    }
}

async function limparAutorizacoes() {
    try {
        verificarSuporte();
        if (portaSerial || writer) await desconectarPorta();
        var portas = await navigator.serial.getPorts();
        for (var i = 0; i < portas.length; i++) {
            try { await portas[i].forget(); } catch (_) {}
        }
        localStorage.removeItem(STORAGE_PORTAS);
        document.getElementById('listaPortas').innerHTML = '';
        portasCache = [];
        atualizarUIEstado(false);
        logStatus('Permissões e nomes removidos. Toque em "Buscar Portas".', 'info');
    } catch (err) {
        logStatus('Erro ao limpar: ' + err.message, 'err');
    }
}

function montarFormDataAcao(acao, copiesOverride) {
    var formData = new FormData();
    formData.append('acao', acao);
    ['empresa','modelo','peca','data','ean'].forEach(function(id) {
        var el = document.getElementById(id);
        if (el) formData.append(id, el.value);
    });
    formData.append('comLogo', document.getElementById('comLogo').checked ? 'true' : 'false');
    Object.keys(PADROES).forEach(function(id) {
        var el = document.getElementById(id);
        if (el) formData.append(id, id === 'copies' && copiesOverride !== undefined ? String(copiesOverride) : el.value);
    });

    if (bmpTargetBytes && bmpTargetBytesPerRow && bmpTargetH && logoBytes === bmpTargetBytes) {
        formData.append('bitmapCustomB64', bytesParaBase64(bmpTargetBytes));
        formData.append('bitmapCustomW', bmpTargetBytesPerRow);
        formData.append('bitmapCustomH', bmpTargetH);
    }
    return formData;
}

async function enviarUnicoPacote(acao, copiesOverride) {
    var formData = montarFormDataAcao(acao, copiesOverride);
    var res = await fetch(ENDPOINT, { method: 'POST', body: formData });
    var json = await res.json();

    if (json.status === 'erro') {
        throw new Error(json.msg || 'desconhecido');
    }

    var binString = atob(json.base64);
    var bytes = new Uint8Array(binString.length);
    for (var i = 0; i < binString.length; i++) bytes[i] = binString.charCodeAt(i);

    var chunkSize = 256;
    for (var offset = 0; offset < bytes.length; offset += chunkSize) {
        if (!writer || !portaSerial) {
            throw new Error('Impressora desconectada durante o envio.');
        }
        var chunk = bytes.slice(offset, offset + chunkSize);
        await writer.write(chunk);
        await dormirMs(10);
    }

    return json;
}

async function executarAcao(acao) {
    if (!writer || !portaSerial) {
        logStatus('Conecte a impressora primeiro!', 'err');
        return;
    }

    var eanEl = document.getElementById('ean');
    if (eanEl) {
        var limpo = (eanEl.value || '').replace(/\D/g, '').substr(0, 13);
        if (eanEl.value !== limpo) eanEl.value = limpo;
    }

    if (acao !== 'imprimir') {
        try {
            logStatus('Gerando comandos...', 'info');
            var json = await enviarUnicoPacote(acao);
            logStatus('Enviado com sucesso (' + json.bytes + ' bytes)!', 'ok');
        } catch (err) {
            logStatus('Erro no envio: ' + err.message, 'err');
        }
        return;
    }

    if (filaAtiva) {
        logStatus('Já existe uma fila de impressão em andamento.', 'warn');
        return;
    }

    var totalEtiquetas = obterQtdFila();
    cancelarFila = false;
    alternarEstadoFila(true);

    try {
        var ultimoJson = null;
        for (var idx = 1; idx <= totalEtiquetas; idx++) {
            if (cancelarFila) {
                atualizarProgressoFila('Fila cancelada em ' + (idx - 1) + '/' + totalEtiquetas + '.', true);
                logStatus('Fila interrompida pelo usuário (' + (idx - 1) + ' de ' + totalEtiquetas + ' enviadas).', 'warn');
                return;
            }

            atualizarProgressoFila('Enviando etiqueta ' + idx + ' de ' + totalEtiquetas + ' (aguardando status + 200ms)...', true);
            logStatus('Enviando etiqueta ' + idx + '/' + totalEtiquetas + '...', 'info');

            ultimoJson = await enviarUnicoPacote('imprimir', 1);

            if (idx < totalEtiquetas) {
                if (cancelarFila) {
                    atualizarProgressoFila('Fila cancelada após ' + idx + '/' + totalEtiquetas + '.', true);
                    logStatus('Fila interrompida pelo usuário (' + idx + ' de ' + totalEtiquetas + ' enviadas).', 'warn');
                    return;
                }

                await dormirMs(DELAY_FILA_MS);
                var st = await verificarStatusImpressora(150);
                if (!st.ok) {
                    atualizarProgressoFila('Pausado em ' + idx + '/' + totalEtiquetas + ': ' + st.statusText, true);
                    logStatus('Impressora alertou: ' + st.statusText + '. Fila pausada.', 'err');
                    return;
                }
            }
        }

        var sufixo = (ultimoJson && ultimoJson.ean) ? ' · EAN: ' + ultimoJson.ean : '';
        atualizarProgressoFila('Concluído: ' + totalEtiquetas + '/' + totalEtiquetas + ' etiquetas enviadas.', true);
        logStatus('Fila finalizada com sucesso (' + totalEtiquetas + ' etiqueta(s), intervalo ' + DELAY_FILA_MS + 'ms)' + sufixo + '!', 'ok');
    } catch (err) {
        atualizarProgressoFila('Erro na fila de impressão.', true);
        logStatus('Erro no envio: ' + err.message, 'err');
    } finally {
        alternarEstadoFila(false);
        cancelarFila = false;
    }
}

if ('serial' in navigator) {
    navigator.serial.addEventListener('disconnect', function(e) {
        if (e.target === portaSerial) {
            cancelarFila = true;
            writer = null;
            portaSerial = null;
            document.querySelectorAll('.porta-item').forEach(function(p) { p.classList.remove('conectada'); });
            document.querySelectorAll('.porta-item .p-info').forEach(function(info) {
                if (info.textContent === '✅ Conectado') info.textContent = 'Toque para conectar';
            });
            document.querySelectorAll('.btn-bt').forEach(function(b) { b.classList.add('pulse'); });
            atualizarUIEstado(false);
            logStatus('Impressora desconectada. Toque em "Buscar Portas".', 'warn');
        }
    });
}

window.addEventListener('beforeunload', function() {
    cancelarFila = true;
    if (writer) { try { writer.releaseLock(); } catch (_) {} }
    if (portaSerial) { try { portaSerial.close(); } catch (_) {} }
    if (bmpOriginalObjectUrl) {
        try { URL.revokeObjectURL(bmpOriginalObjectUrl); } catch (_) {}
    }
});

(function detectarAndroid() {
    var ua = navigator.userAgent || '';
    var isAndroid = /Android/i.test(ua) && !/CrOS/i.test(ua);
    if (isAndroid) {
        document.body.classList.add('is-android');
    } else {
        document.body.classList.add('is-desktop');
    }
    var b1 = document.getElementById('btnBuscar');
    var b2 = document.getElementById('btnBuscarMobile');
    if (isAndroid) {
        if (b1) b1.style.display = 'none';
        if (b2) b2.style.display = 'flex';
    } else {
        if (b1) b1.style.display = 'flex';
        if (b2) b2.style.display = 'none';
    }
})();

document.querySelectorAll('#configBody input[type="text"]').forEach(function(el) {
    el.addEventListener('input', salvarConfig);
    el.addEventListener('change', salvarConfig);
});

(async function init() {
    atualizarUIModoFundo();
    if (!('serial' in navigator)) {
        logStatus('Navegador sem Web Serial. Use Chrome no Android com HTTPS.', 'err');
        return;
    }
    carregarConfig();
    bindPreview();
    drawPreview();
    carregarLogo();
    carregarBitmapAtivo();
    try {
        var portas = await navigator.serial.getPorts();
        portasCache = portas;
        if (portas.length > 0) {
            logStatus(portas.length + ' porta(s) disponível(is). Toque em "Buscar Portas".', 'info');
        }
    } catch (_) {}
})();
</script>
</body>
</html>