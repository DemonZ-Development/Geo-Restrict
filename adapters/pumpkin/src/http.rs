wit_bindgen::generate!({
    path: "wit",
    world: "http-client",
    generate_all,
});

use core::future::{Future, poll_fn};
use core::pin::pin;
use core::task::Poll;

use wasi::http::types::{
    ErrorCode, Fields, Method, Request, RequestOptions, Response, Scheme, Trailers,
};

fn ready_trailers()
-> wit_bindgen::rt::async_support::FutureReader<Result<Option<Trailers>, ErrorCode>> {
    let (writer, reader) = unsafe {
        wit_bindgen::rt::async_support::future_new(
            || Ok(None),
            <Result<Option<Trailers>, ErrorCode> as wit_future::FuturePayload>::VTABLE,
        )
    };
    drop(writer);
    reader
}

fn ready_ok() -> wit_bindgen::rt::async_support::FutureReader<Result<(), ErrorCode>> {
    let (writer, reader) = unsafe {
        wit_bindgen::rt::async_support::future_new(
            || Ok(()),
            <Result<(), ErrorCode> as wit_future::FuturePayload>::VTABLE,
        )
    };
    drop(writer);
    reader
}

type PendingBody = (wit_bindgen::rt::async_support::StreamWriter<u8>, Vec<u8>);
type RequestBody = (
    Option<wit_bindgen::rt::async_support::StreamReader<u8>>,
    Option<PendingBody>,
);

fn build_request_body(body: &[u8]) -> RequestBody {
    if body.is_empty() {
        return (None, None);
    }
    let (writer, reader) = unsafe {
        wit_bindgen::rt::async_support::stream_new(<u8 as wit_stream::StreamPayload>::VTABLE)
    };
    (Some(reader), Some((writer, body.to_vec())))
}

async fn send_with_body(
    request: Request,
    pending_body: Option<PendingBody>,
) -> Result<Response, ErrorCode> {
    let Some((mut writer, payload)) = pending_body else {
        return wasi::http::client::send(request).await;
    };
    let mut send_fut = pin!(wasi::http::client::send(request));
    let mut write_fut = pin!(async move {
        let _ = writer.write_all(payload).await;
        drop(writer);
    });
    let mut write_done = false;
    poll_fn(|cx| {
        if !write_done && write_fut.as_mut().poll(cx).is_ready() {
            write_done = true;
        }
        match send_fut.as_mut().poll(cx) {
            Poll::Ready(result) => Poll::Ready(result),
            Poll::Pending => Poll::Pending,
        }
    })
    .await
}

pub async fn request(
    method: Method,
    address: &str,
    token: &str,
    body: &[u8],
    timeout_ms: u64,
) -> Result<(u16, Vec<u8>), String> {
    let url = url::Url::parse(address).map_err(|_| "Invalid HTTP URL".to_string())?;
    let user_agent = format!("GeoRestrict/{} (Pumpkin)", env!("CARGO_PKG_VERSION")).into_bytes();
    let mut header_entries: Vec<(String, Vec<u8>)> = vec![
        ("user-agent".to_string(), user_agent),
        ("accept".to_string(), b"application/json".to_vec()),
    ];
    if !token.is_empty() {
        header_entries.push((
            "authorization".to_string(),
            format!("Bearer {token}").into_bytes(),
        ));
        header_entries.push(("x-georestrict-token".to_string(), token.as_bytes().to_vec()));
    }
    if !body.is_empty() {
        header_entries.push(("content-type".to_string(), b"application/json".to_vec()));
        header_entries.push((
            "content-length".to_string(),
            body.len().to_string().into_bytes(),
        ));
    }
    let headers = Fields::from_list(&header_entries).map_err(|_| "Invalid header".to_string())?;
    let options = RequestOptions::new();
    let timeout_ns = timeout_ms.saturating_mul(1_000_000);
    let _ = options.set_connect_timeout(Some(timeout_ns));
    let _ = options.set_first_byte_timeout(Some(timeout_ns));
    let _ = options.set_between_bytes_timeout(Some(timeout_ns));
    let (body_stream, pending_body) = build_request_body(body);
    let (request, _body_done) = Request::new(headers, body_stream, ready_trailers(), Some(options));
    request
        .set_method(&method)
        .map_err(|_| "Invalid method".to_string())?;
    let scheme = if url.scheme() == "https" {
        Scheme::Https
    } else {
        Scheme::Http
    };
    request
        .set_scheme(Some(&scheme))
        .map_err(|_| "Invalid scheme".to_string())?;
    request
        .set_authority(Some(
            &url[url::Position::BeforeHost..url::Position::AfterPort],
        ))
        .map_err(|_| "Invalid authority".to_string())?;
    request
        .set_path_with_query(Some(
            &url[url::Position::BeforePath..url::Position::AfterQuery],
        ))
        .map_err(|_| "Invalid path".to_string())?;
    let response: Response = send_with_body(request, pending_body)
        .await
        .map_err(|_| "HTTP request failed".to_string())?;
    let status = response.get_status_code();
    let (stream, _trailers) = Response::consume_body(response, ready_ok());
    let data = stream.collect().await;
    if data.len() > 65_536 {
        return Err("HTTP response exceeds 64 KiB".into());
    }
    Ok((status, data))
}

pub fn method_get() -> Method {
    Method::Get
}

pub fn method_post() -> Method {
    Method::Post
}
