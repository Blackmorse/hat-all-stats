import os
import sys

import trafilatura
from clickhouse_driver import Client
from langchain_text_splitters import (
    MarkdownHeaderTextSplitter,
    RecursiveCharacterTextSplitter,
)
from openai import OpenAI

document_path = sys.argv[1]
embedding_model = os.getenv("EMBEDDING_MODEL", "text-embedding-3-small")

with open(document_path, "r") as f:
    html = f.read()

text = trafilatura.extract(html, output_format = "markdown")
headers_to_split_on = [
    ("#", "h1"),
    ("##", "h2"),
    ("###", "h3"),
]

splitter = MarkdownHeaderTextSplitter(headers_to_split_on=headers_to_split_on, strip_headers=False)
chunks = splitter.split_text(text)


char_splitter = RecursiveCharacterTextSplitter(
    chunk_size=512,
    chunk_overlap=50,
)
final_chunks = char_splitter.split_documents(chunks)
client = Client(
    os.getenv("CLICKHOUSE_HOST", "localhost"),
    port=int(os.getenv("CLICKHOUSE_PORT", "9000")),
    user=os.getenv("CLICKHOUSE_USER", "default"),
    password=os.getenv("CLICKHOUSE_PASSWORD", ""),
)
openai_client = OpenAI()

print(len(final_chunks))
count = 0
for chunk in final_chunks:
    response = openai_client.embeddings.create(
        model=embedding_model,
        input=chunk.page_content,
    )
    vector = response.data[0].embedding
    client.execute("Insert into hattrick.embeddings (vector, text) VALUES", [(vector, chunk.page_content)])
    count += 1
    print(count)